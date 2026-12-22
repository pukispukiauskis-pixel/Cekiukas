package lt.cekiukas.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lt.cekiukas.app.data.local.CategoryNode
import lt.cekiukas.app.data.local.PendingReceiptEntity
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.local.RecurringEntryEntity
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.ui.BudgetSummary
import lt.cekiukas.app.ui.CategoryLimitAlert
import lt.cekiukas.app.ui.HomeUiState
import lt.cekiukas.app.ui.TimelineEntry
import lt.cekiukas.app.ui.components.CategoryGlassIconCircle
import lt.cekiukas.app.ui.components.CekiukasEmblem
import lt.cekiukas.app.ui.components.GlassCard
import lt.cekiukas.app.ui.components.InteractiveReceiptCalendarDialog
import lt.cekiukas.app.ui.components.LocalParallaxTilt
import lt.cekiukas.app.ui.components.pressScaleClickable
import lt.cekiukas.app.ui.resolvePrimaryCategory
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class RecurringConfirmItem(
    val entry: RecurringEntryEntity,
    val dueDateIso: String,
    val amount: Double
)

private val LITHUANIAN_MONTHS_TITLE = listOf(
    "Sausis", "Vasaris", "Kovas", "Balandis", "Gegužė", "Birželis",
    "Liepa", "Rugpjūtis", "Rugsėjis", "Spalis", "Lapkritis", "Gruodis"
)

private val LITHUANIAN_MONTHS_ACCUSATIVE = listOf(
    "sausį", "vasarį", "kovą", "balandį", "gegužę", "birželį",
    "liepą", "rugpjūtį", "rugsėjį", "spalį", "lapkritį", "gruodį"
)

private val TIME_HH_MM = DateTimeFormatter.ofPattern("HH:mm")

/**
 * „Antrasis variantas“ – Dark Forest Emerald Glassmorphism pagrindinis ekranas:
 * 1) Viršutinė juosta su švytinčia emblema, mėnesio perjungikliu, pranešimų varpeliu ir nustatymais.
 * 2) Pagrindinė biudžeto kortelė („Liko šį mėnesį“) su smaragdine Bezier tempo kreive.
 * 3) DI įžvalgų kapsulė su balso įvedimo mikrofonu.
 * 4) 3 greitųjų veiksmų plytelės (Skenuoti čekį / Komunaliniai / Be čekio) – jokio dubliavimo.
 * 5) Paskutinės 3 išlaidos su nuoroda „Rodyti visus (N) ›“.
 */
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
    onOpenSettings: () -> Unit = {},
    onOpenAllReceipts: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onProcessPendingQueue: () -> Unit,
    onConfirmRecurringExpenses: (List<RecurringConfirmItem>) -> Unit = {},
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
    onReceiptClick: (Long) -> Unit,
    onOpenCamera: () -> Unit = {},
    onOpenUtilityBill: () -> Unit = {},
    openExpenseWithoutReceiptSignal: Int = 0,
    onAddExpenseWithoutReceipt: (
        title: String,
        amount: Double,
        category: String,
        subcategory: String,
        dateIso: String,
        attachmentImagePath: String?
    ) -> Unit = { _, _, _, _, _, _ -> },
    onAddIncome: (title: String, amount: Double, dateIso: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }

    var showIncomeDialog by remember { mutableStateOf(false) }
    var showExpenseWithoutReceiptDialog by remember { mutableStateOf(false) }
    var voicePrefillAmount by remember { mutableStateOf("") }
    var voicePrefillNote by remember { mutableStateOf("") }
    var showReceiptCalendar by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showRecurringConfirmDialog by remember { mutableStateOf(false) }

    val voiceInputLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                val (parsedNote, parsedAmount) = parseSpokenExpense(spoken)
                voicePrefillNote = parsedNote
                voicePrefillAmount = parsedAmount
                showExpenseWithoutReceiptDialog = true
            }
        }
    }

    fun launchVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "lt-LT")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Pasakykite išlaidą, pvz.: Kava 4,50 €")
        }
        val launched = runCatching { voiceInputLauncher.launch(intent) }.isSuccess
        if (!launched) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Balso atpažinimas nepasiekiamas – atidaromas rankinis įvedimas")
            }
            voicePrefillNote = ""
            voicePrefillAmount = ""
            showExpenseWithoutReceiptDialog = true
        }
    }

    LaunchedEffect(openExpenseWithoutReceiptSignal) {
        if (openExpenseWithoutReceiptSignal > 0) {
            voicePrefillNote = ""
            voicePrefillAmount = ""
            showExpenseWithoutReceiptDialog = true
        }
    }

    val receiptDates = remember(allReceipts) {
        allReceipts.mapNotNull { runCatching { LocalDate.parse(it.receipt.dateIso) }.getOrNull() }.toSet()
    }

    val dueRecurringExpenses = remember(recurringEntries, allReceipts, state.periodStart, state.periodEnd, today) {
        computeDueRecurringExpenses(
            recurringEntries = recurringEntries,
            allReceipts = allReceipts,
            periodStart = state.periodStart,
            periodEnd = state.periodEnd,
            today = today
        )
    }

    val notificationCount = remember(
        state.limitAlerts.size,
        dueRecurringExpenses.size,
        pendingReceipts.size,
        showBackupReminder
    ) {
        state.limitAlerts.size +
            dueRecurringExpenses.size +
            (if (pendingReceipts.isNotEmpty()) 1 else 0) +
            (if (showBackupReminder) 1 else 0)
    }

    // Mėnesio pavadinimas viršutinei stiklinei kapsulei („Gruodis 2026“)
    val monthPillLabel = remember(state.periodStart) {
        val monthTitle = LITHUANIAN_MONTHS_TITLE[(state.periodStart.monthValue - 1).coerceIn(0, 11)]
        "$monthTitle ${state.periodStart.year}"
    }

    // Išlaidų tempo taškai smaragdinei Bezier kreivei biudžeto kortelėje
    val sparklinePoints = remember(state.dayGroups, state.periodStart, state.periodEnd, today) {
        computeBudgetPaceSeries(state.dayGroups, state.periodStart, state.periodEnd, today)
    }

    // Dinaminė DI įžvalga pagal vartotojo realius čekius
    val aiInsightText = remember(allReceipts, state.periodStart, state.periodEnd) {
        computeAiInsightText(allReceipts, state.periodStart, state.periodEnd)
    }

    // Paskutinės 3 išlaidos (iš šio laikotarpio; jei tuščia – naujausios iš visos istorijos)
    val periodReceipts = remember(state.dayGroups) {
        state.dayGroups
            .flatMap { it.entries }
            .filterIsInstance<TimelineEntry.Receipt>()
            .sortedWith(compareByDescending<TimelineEntry.Receipt> { it.date }.thenByDescending { it.sortKey })
    }
    val latestThreeReceipts = remember(periodReceipts, allReceipts) {
        if (periodReceipts.isNotEmpty()) {
            periodReceipts.take(3)
        } else {
            allReceipts
                .sortedWith(compareByDescending<ReceiptWithItems> { it.receipt.dateIso }.thenByDescending { it.receipt.createdAt })
                .take(3)
                .map { rwi ->
                    val d = runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrElse { LocalDate.now() }
                    TimelineEntry.Receipt(rwi, d)
                }
        }
    }
    val totalReceiptsBadgeCount = if (periodReceipts.isNotEmpty()) periodReceipts.size else allReceipts.size
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val tilt = LocalParallaxTilt.current
    val maxCardShiftPx = with(LocalDensity.current) { 5.dp.toPx() }
    val cardParallaxModifier = Modifier.graphicsLayer {
        translationX = -tilt.x * maxCardShiftPx
        translationY = -tilt.y * maxCardShiftPx
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 120.dp + navBarBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. VIRŠUTINĖ JUOSTA: Emblema + „Čekiukas“ | ‹ Gruodis 2026 › | Varpelis + Nustatymai
            item(key = "top_bar") {
                StaggeredFloatIn(index = 0) {
                    EmeraldHomeTopBar(
                        monthLabel = monthPillLabel,
                        notificationCount = notificationCount,
                        onPreviousPeriod = onPreviousPeriod,
                        onNextPeriod = onNextPeriod,
                        onMonthClick = { showReceiptCalendar = true },
                        onNotificationsClick = { showNotificationsDialog = true },
                        onSettingsClick = onOpenSettings
                    )
                }
            }

            // 2. CENTRINIS 3D SKYSTO STIKLO BIUDŽETO RUTULYS (be kortelės ar rėmelio aplink)
            item(key = "budget_hero") {
                StaggeredFloatIn(index = 1) {
                    FramelessLiquidBudgetOrb(
                        budget = state.budget,
                        onAddIncomeClick = { showIncomeDialog = true },
                        modifier = cardParallaxModifier
                    )
                }
            }

            // 3. DI ĮŽVALGŲ JUOSTA (RoundedCornerShape(50) + mikrofonas ir garso banga)
            item(key = "ai_insight") {
                StaggeredFloatIn(index = 2) {
                    AiInsightCapsule(
                        text = aiInsightText,
                        onInsightClick = onOpenAnalytics,
                        onMicClick = ::launchVoiceInput,
                        modifier = cardParallaxModifier
                    )
                }
            }

            // 4. 3 HORIZONTALŪS KAPSULINIAI MYGTUKAI (CircleShape, 56.dp, ikona kairėje + tekstas dešinėje)
            item(key = "quick_actions") {
                StaggeredFloatIn(index = 3) {
                    QuickActionPillsRow(
                        onScanReceipt = onOpenCamera,
                        onOpenUtilities = onOpenUtilityBill,
                        onOpenNoReceipt = {
                            voicePrefillNote = ""
                            voicePrefillAmount = ""
                            showExpenseWithoutReceiptDialog = true
                        },
                        modifier = cardParallaxModifier
                    )
                }
            }

            // 5. PASKUTINĖS IŠLAIDOS (vienas bendras stiklo konteineris su handle ir plonais Divider)
            item(key = "recent_expenses_sheet") {
                StaggeredFloatIn(index = 4) {
                    RecentExpensesGlassSheet(
                        entries = latestThreeReceipts,
                        totalCount = totalReceiptsBadgeCount,
                        today = today,
                        onShowAll = onOpenAllReceipts,
                        onReceiptClick = onReceiptClick
                    )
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
        val initialMonth = remember(state.periodStart) {
            YearMonth.of(state.periodStart.year, state.periodStart.month)
        }
        InteractiveReceiptCalendarDialog(
            initialMonth = initialMonth,
            selectedDate = null,
            receiptDates = receiptDates,
            onSelectDate = { picked ->
                onJumpToDate(picked)
                showReceiptCalendar = false
            },
            onClearFilter = { showReceiptCalendar = false },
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
            initialAmountText = voicePrefillAmount,
            initialNoteText = voicePrefillNote,
            onDismiss = { showExpenseWithoutReceiptDialog = false },
            onSave = { title, amount, category, subcategory, dateIso, attachmentPath ->
                onAddExpenseWithoutReceipt(title, amount, category, subcategory, dateIso, attachmentPath)
                showExpenseWithoutReceiptDialog = false
            }
        )
    }

    if (showNotificationsDialog) {
        NotificationsCenterDialog(
            limitAlerts = state.limitAlerts,
            dueRecurringCount = dueRecurringExpenses.size,
            pendingQueueCount = pendingReceipts.size,
            isProcessingQueue = isProcessingQueue,
            showBackupReminder = showBackupReminder,
            onOpenRecurringConfirm = {
                showNotificationsDialog = false
                showRecurringConfirmDialog = true
            },
            onAnalyzeQueue = {
                showNotificationsDialog = false
                onProcessPendingQueue()
            },
            onOpenSettings = {
                showNotificationsDialog = false
                onOpenSettings()
            },
            onDismiss = { showNotificationsDialog = false }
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
}

// ---------- Kaskadinis kortelių išplaukimas atidarius ekraną (50 ms žingsniu, spring) ----------

@Composable
private fun StaggeredFloatIn(
    index: Int,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(0f) }
    val initialOffsetPx = with(LocalDensity.current) { 26.dp.toPx() }

    LaunchedEffect(Unit) {
        delay(index * 50L)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    Box(
        modifier = Modifier.graphicsLayer {
            val v = progress.value
            alpha = v.coerceIn(0f, 1f)
            translationY = (1f - v) * initialOffsetPx
        }
    ) {
        content()
    }
}

// ---------- 1. Viršutinė juosta ----------

@Composable
private fun EmeraldHomeTopBar(
    monthLabel: String,
    notificationCount: Int,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onMonthClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val currentPrev by rememberUpdatedState(onPreviousPeriod)
    val currentNext by rememberUpdatedState(onNextPeriod)
    val swipeThresholdPx = with(LocalDensity.current) { 40.dp.toPx() }
    val emerald = ForestColors.Emerald
    val isDark = ForestColors.IsDark

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Kairė: Švytinti emblema + „Čekiukas“
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CekiukasEmblem(size = 32.dp)
            Text(
                text = "Čekiukas",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ForestColors.TextPrimary,
                maxLines = 1
            )
        }

        // Vidurys: Stiklinis mėnesio perjungiklis „‹ Gruodis 2026 ›“ (CircleShape)
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (isDark) Color(0xCC0C1D16) else Color(0xEEFFFFFF)
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFFFF3D6).copy(alpha = if (isDark) 0.30f else 0.20f),
                            emerald.copy(alpha = if (isDark) 0.35f else 0.25f)
                        )
                    ),
                    shape = CircleShape
                )
                .pointerInput(swipeThresholdPx) {
                    var totalDragX = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDragX = 0f },
                        onHorizontalDrag = { _, drag -> totalDragX += drag },
                        onDragEnd = {
                            when {
                                totalDragX > swipeThresholdPx -> currentPrev()
                                totalDragX < -swipeThresholdPx -> currentNext()
                            }
                            totalDragX = 0f
                        },
                        onDragCancel = { totalDragX = 0f }
                    )
                }
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .pressScaleClickable(pressedScale = 0.88f, onClick = onPreviousPeriod),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Ankstesnis mėnuo",
                    tint = ForestColors.ChampagneGold,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = monthLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = ForestColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .pressScaleClickable(pressedScale = 0.94f, onClick = onMonthClick)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .pressScaleClickable(pressedScale = 0.88f, onClick = onNextPeriod),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Kitas mėnuo",
                    tint = ForestColors.ChampagneGold,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Dešinė: Pranešimų varpelis + Nustatymų krumpliaratis
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box {
                IconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = "Pranešimai",
                        tint = ForestColors.TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                if (notificationCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(ForestColors.ChampagneGold)
                    )
                }
            }
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Nustatymai",
                    tint = ForestColors.TextPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

// ---------- 2. Centrinis 3D skysto stiklo biudžeto rutulys (tiesiai ant Aurora fono, be kortelės) ----------

@Composable
private fun FramelessLiquidBudgetOrb(
    budget: BudgetSummary,
    onAddIncomeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isNegative = budget.remaining < 0.0
    val emerald = ForestColors.Emerald
    val mint = ForestColors.Mint
    val gold = ForestColors.ChampagneGold
    val coral = ForestColors.Coral
    val isDark = ForestColors.IsDark

    val targetFill = when {
        isNegative -> 0.16f
        budget.available > 0.0 -> budget.remainingFraction.coerceIn(0.12f, 0.90f)
        else -> 0.56f
    }
    val animatedFill by animateFloatAsState(
        targetValue = targetFill,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessVeryLow),
        label = "orbFill"
    )

    val waveTransition = rememberInfiniteTransition(label = "liquidOrbWave")
    val wavePhase1 by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase1"
    )
    val wavePhase2 by waveTransition.animateFloat(
        initialValue = (2.0 * PI).toFloat(),
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase2"
    )
    val particlePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "particlePhase"
    )
    val orbitAngle by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    val remainingDisplay = Formatters.formatEur(budget.remaining)
    val spentSubtitle = if (budget.available > 0.0) {
        "Išleista ${Formatters.formatEur(budget.spent)} iš ${Formatters.formatEur(budget.available)}"
    } else {
        "Išleista ${Formatters.formatEur(budget.spent)}"
    }

    val liquidPrimary = if (isNegative) coral else emerald
    val liquidBright = if (isNegative) Color(0xFFFF9AA2) else mint
    val orbBgTop = if (isDark) Color(0xFF102A1F).copy(alpha = 0.56f) else Color(0xFFE7F5EE)
    val orbBgBottom = if (isDark) Color(0xFF040D09).copy(alpha = 0.80f) else Color(0xFFD5EDE1)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(248.dp),
            contentAlignment = Alignment.Center
        ) {
            // Kompaktiškas stiklinis „+ Pajamos“ kapsulinis mygtukas viršuje dešinėje šalia rutulio
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF142D22).copy(alpha = if (isDark) 0.72f else 0.16f),
                                Color(0xFF0A1912).copy(alpha = if (isDark) 0.82f else 0.12f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFFFF3D6).copy(alpha = 0.52f),
                                gold.copy(alpha = 0.48f),
                                emerald.copy(alpha = 0.25f)
                            )
                        ),
                        shape = CircleShape
                    )
                    .pressScaleClickable(pressedScale = 0.93f, onClick = onAddIncomeClick)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = gold,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Pajamos",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = gold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            // 3D Skysto stiklo rutulys (~220.dp skersmens) su galine ir priekine elipsinės orbitos dalimis
            Canvas(
                modifier = Modifier
                    .size(width = 296.dp, height = 244.dp)
                    .graphicsLayer { clip = false }
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val orbRadius = 110.dp.toPx() // 220.dp skersmuo
                val ringRx = orbRadius * 1.28f
                val ringRy = orbRadius * 0.38f
                val ringTiltDeg = -20f
                val ringTopLeft = Offset(cx - ringRx, cy - ringRy)
                val ringSize = Size(ringRx * 2f, ringRy * 2f)

                // Švelnus išorinis smaragdo + šampaninio aukso švytėjimas už rutulio
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            liquidPrimary.copy(alpha = if (isDark) 0.26f else 0.14f),
                            gold.copy(alpha = if (isDark) 0.09f else 0.04f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = orbRadius * 1.32f
                    ),
                    radius = orbRadius * 1.32f,
                    center = Offset(cx, cy)
                )

                // 1) GALINĖ įstrižai pakreipto šampaninio aukso elipsinio žiedo pusė (UŽ rutulio)
                rotate(degrees = ringTiltDeg, pivot = Offset(cx, cy)) {
                    drawArc(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                gold.copy(alpha = 0.22f),
                                Color(0xFFFFF3D6).copy(alpha = 0.55f),
                                gold.copy(alpha = 0.20f)
                            )
                        ),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = ringTopLeft,
                        size = ringSize,
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // 2) PATS RUTULYS (stiklo kūnas, 2 banguojančios smaragdinės bangos, auksinės dalelės, atspindžiai)
                val spherePath = Path().apply {
                    addOval(
                        androidx.compose.ui.geometry.Rect(
                            left = cx - orbRadius,
                            top = cy - orbRadius,
                            right = cx + orbRadius,
                            bottom = cy + orbRadius
                        )
                    )
                }

                clipPath(spherePath) {
                    // Skaidrus stiklo pagrindas
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(orbBgTop, orbBgBottom),
                            center = Offset(cx - orbRadius * 0.25f, cy - orbRadius * 0.30f),
                            radius = orbRadius * 1.35f
                        ),
                        radius = orbRadius,
                        center = Offset(cx, cy)
                    )

                    val orbBottom = cy + orbRadius
                    val liquidBaseY = orbBottom - (orbRadius * 2f) * animatedFill

                    // Galinė persidengianti banga
                    val backWave = Path().apply {
                        val amp = 6.dp.toPx()
                        moveTo(cx - orbRadius, orbBottom)
                        var x = cx - orbRadius
                        while (x <= cx + orbRadius + 4f) {
                            val normX = (x - (cx - orbRadius)) / (orbRadius * 2f)
                            val y = liquidBaseY - 3.dp.toPx() + sin(normX * 2.0f * PI + wavePhase2).toFloat() * amp
                            lineTo(x, y)
                            x += 4f
                        }
                        lineTo(cx + orbRadius, orbBottom)
                        close()
                    }
                    drawPath(
                        path = backWave,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                liquidBright.copy(alpha = 0.34f),
                                liquidPrimary.copy(alpha = 0.54f)
                            ),
                            startY = liquidBaseY - 12.dp.toPx(),
                            endY = orbBottom
                        )
                    )

                    // Priekinė persidengianti smaragdinė banga
                    val frontWave = Path().apply {
                        val amp = 7.dp.toPx()
                        moveTo(cx - orbRadius, orbBottom)
                        var x = cx - orbRadius
                        while (x <= cx + orbRadius + 4f) {
                            val normX = (x - (cx - orbRadius)) / (orbRadius * 2f)
                            val y = liquidBaseY + sin(normX * 2.3f * PI + wavePhase1).toFloat() * amp
                            lineTo(x, y)
                            x += 4f
                        }
                        lineTo(cx + orbRadius, orbBottom)
                        close()
                    }
                    drawPath(
                        path = frontWave,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                liquidBright.copy(alpha = 0.62f),
                                liquidPrimary.copy(alpha = 0.78f),
                                Color(0xFF043A27).copy(alpha = 0.90f)
                            ),
                            startY = liquidBaseY - 8.dp.toPx(),
                            endY = orbBottom
                        )
                    )

                    // Šviesi skysčio paviršiaus briauna
                    val crestPath = Path().apply {
                        val amp = 7.dp.toPx()
                        var first = true
                        var x = cx - orbRadius
                        while (x <= cx + orbRadius + 4f) {
                            val normX = (x - (cx - orbRadius)) / (orbRadius * 2f)
                            val y = liquidBaseY + sin(normX * 2.3f * PI + wavePhase1).toFloat() * amp
                            if (first) {
                                moveTo(x, y)
                                first = false
                            } else {
                                lineTo(x, y)
                            }
                            x += 4f
                        }
                    }
                    drawPath(
                        path = crestPath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFFFF5DC).copy(alpha = 0.72f),
                                liquidBright.copy(alpha = 0.88f),
                                Color.Transparent
                            )
                        ),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Kelios smulkios švytinčios auksinės dalelės skysčio viduje
                    val goldParticles = listOf(
                        Triple(-0.46f, 0.28f, 2.2f),
                        Triple(-0.18f, 0.52f, 1.8f),
                        Triple(0.24f, 0.34f, 2.5f),
                        Triple(0.48f, 0.56f, 1.7f),
                        Triple(-0.04f, 0.72f, 2.0f),
                        Triple(0.32f, 0.74f, 1.5f)
                    )
                    goldParticles.forEachIndexed { idx, (relX, relDepth, radiusDp) ->
                        val driftY = ((particlePhase + idx * 0.19f) % 1f - 0.5f) * 14.dp.toPx()
                        val px = cx + relX * orbRadius
                        val py = (liquidBaseY + (orbBottom - liquidBaseY) * relDepth + driftY)
                            .coerceIn(liquidBaseY + 6.dp.toPx(), orbBottom - 8.dp.toPx())
                        drawCircle(
                            color = gold.copy(alpha = 0.38f),
                            radius = (radiusDp * 2.2f).dp.toPx(),
                            center = Offset(px, py)
                        )
                        drawCircle(
                            color = Color(0xFFFFF6DE).copy(alpha = 0.90f),
                            radius = radiusDp.dp.toPx(),
                            center = Offset(px, py)
                        )
                    }

                    // Šiltas šampaninio aukso švytėjimas apačioje dešinėje
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                gold.copy(alpha = if (isDark) 0.34f else 0.24f),
                                gold.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(cx + orbRadius * 0.48f, cy + orbRadius * 0.52f),
                            radius = orbRadius * 0.78f
                        ),
                        radius = orbRadius * 0.78f,
                        center = Offset(cx + orbRadius * 0.48f, cy + orbRadius * 0.52f)
                    )

                    // Skaidraus stiklo šviesos atspindys viršuje kairėje
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDark) 0.30f else 0.55f),
                                Color.White.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            center = Offset(cx - orbRadius * 0.36f, cy - orbRadius * 0.46f),
                            radius = orbRadius * 0.60f
                        ),
                        topLeft = Offset(cx - orbRadius * 0.80f, cy - orbRadius * 0.86f),
                        size = Size(orbRadius * 1.04f, orbRadius * 0.66f)
                    )
                }

                // Stiklo rutulio kontūras su šviesos atspindžiu ir šampaninio aukso kraštu
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.50f),
                            Color(0xFFFFF2D1).copy(alpha = 0.22f),
                            emerald.copy(alpha = 0.24f),
                            gold.copy(alpha = 0.42f)
                        ),
                        start = Offset(cx - orbRadius, cy - orbRadius),
                        end = Offset(cx + orbRadius, cy + orbRadius)
                    ),
                    radius = orbRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.6.dp.toPx())
                )

                // 3) PRIEKINĖ įstrižai pakreipto šampaninio aukso elipsinio žiedo pusė (VIRŠ rutulio)
                rotate(degrees = ringTiltDeg, pivot = Offset(cx, cy)) {
                    // Minkštas auksinis švytėjimas
                    drawArc(
                        color = gold.copy(alpha = 0.28f),
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = ringTopLeft,
                        size = ringSize,
                        style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Plonas ryškus šampaninio aukso žiedas
                    drawArc(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                gold.copy(alpha = 0.35f),
                                Color(0xFFFFF6DE).copy(alpha = 0.95f),
                                gold.copy(alpha = 0.90f),
                                gold.copy(alpha = 0.35f)
                            )
                        ),
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = ringTopLeft,
                        size = ringSize,
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Skriejantis šampaninio aukso šviesos žybsnis ant priekinės orbitos dalies
                    val rad = (orbitAngle % 360f) * (PI / 180.0)
                    val gx = cx + (ringRx * cos(rad)).toFloat()
                    val gy = cy + (ringRy * sin(rad)).toFloat()
                    if (sin(rad) >= -0.05) {
                        drawCircle(
                            color = gold.copy(alpha = 0.45f),
                            radius = 7.dp.toPx(),
                            center = Offset(gx, gy)
                        )
                        drawCircle(
                            color = Color(0xFFFFF9EB),
                            radius = 2.6.dp.toPx(),
                            center = Offset(gx, gy)
                        )
                    }
                }
            }

            // Tekstas rutulio centre: žalias taškelis + „Liko šį mėnesį“, didelis baltas likutis, „Išleista ... iš ...“
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 52.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isNegative) coral else mint)
                    )
                    Text(
                        text = "Liko šį mėnesį",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (isDark) Color(0xFFD6F5E6) else ForestColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = remainingDisplay,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = if (remainingDisplay.length > 10) 24.sp else 29.sp,
                        letterSpacing = (-0.6).sp
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isNegative) coral else Color.White,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = spentSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDark) Color(0xFFE8F5EE).copy(alpha = 0.88f) else ForestColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!budget.hasAnyIncome) {
            Text(
                text = "Pridėkite mėnesio pajamas, kad rutulys rodytų tikslų likutį →",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = gold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .pressScaleClickable(onClick = onAddIncomeClick)
                    .padding(vertical = 2.dp)
            )
        }
    }
}

// ---------- 3. DI įžvalgų juosta (RoundedCornerShape(50) + auksinė ✦ + mikrofonas ir garso banga) ----------

@Composable
private fun AiInsightCapsule(
    text: String,
    onInsightClick: () -> Unit,
    onMicClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gold = ForestColors.ChampagneGold
    val isDark = ForestColors.IsDark

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onInsightClick,
        cornerRadius = 50.dp,
        goldAccentBorder = true,
        contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 7.dp, bottom = 7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = gold,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(9.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = ForestColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(gold.copy(alpha = if (isDark) 0.16f else 0.14f))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFFFF3D6).copy(alpha = 0.45f), gold.copy(alpha = 0.45f))
                        ),
                        shape = CircleShape
                    )
                    .pressScaleClickable(pressedScale = 0.90f, onClick = onMicClick)
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Įvesti balsu",
                    tint = gold,
                    modifier = Modifier.size(16.dp)
                )
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = gold.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

// ---------- 4. 3 horizontalūs kapsuliniai mygtukai (CircleShape, 56.dp, ikona KAIRĖJE + tekstas DEŠINĖJE) ----------

@Composable
private fun QuickActionPillsRow(
    onScanReceipt: () -> Unit,
    onOpenUtilities: () -> Unit,
    onOpenNoReceipt: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HorizontalQuickActionPill(
            title = "Skenuoti",
            subtitle = "DI analizė",
            icon = Icons.Default.PhotoCamera,
            highlighted = true,
            onClick = onScanReceipt,
            modifier = Modifier.weight(1f)
        )
        HorizontalQuickActionPill(
            title = "Komunaliniai",
            subtitle = "Sąskaitos, kuras",
            icon = Icons.Default.Home,
            highlighted = false,
            onClick = onOpenUtilities,
            modifier = Modifier.weight(1f)
        )
        HorizontalQuickActionPill(
            title = "Be čekio",
            subtitle = "Grynieji, turgus",
            icon = Icons.Default.Edit,
            highlighted = false,
            onClick = onOpenNoReceipt,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HorizontalQuickActionPill(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gold = ForestColors.ChampagneGold
    val isDark = ForestColors.IsDark

    val bgBrush = if (highlighted) {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFF2ED188), Color(0xFF059669))
        )
    } else if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF173629).copy(alpha = 0.50f),
                Color(0xFF091610).copy(alpha = 0.72f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xF5FFFFFF), Color(0xE8F3FAF6))
        )
    }

    val borderBrush = if (highlighted) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.55f),
                Color(0xFF6EE7B7).copy(alpha = 0.35f),
                Color.White.copy(alpha = 0.08f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFFFF3D6).copy(alpha = if (isDark) 0.38f else 0.25f),
                gold.copy(alpha = if (isDark) 0.42f else 0.45f),
                Color.White.copy(alpha = 0.06f)
            )
        )
    }

    val iconTint = if (highlighted) Color.White else gold
    val titleColor = if (highlighted) Color.White else ForestColors.TextPrimary
    val subtitleColor = if (highlighted) Color.White.copy(alpha = 0.88f) else ForestColors.TextSecondary

    Row(
        modifier = modifier
            .height(56.dp)
            .pressScaleClickable(pressedScale = 0.94f, strongHaptic = highlighted, onClick = onClick)
            .then(
                if (highlighted) {
                    Modifier.shadow(
                        elevation = 12.dp,
                        shape = CircleShape,
                        ambientColor = Color(0xFF10B981),
                        spotColor = Color(0xFF10B981)
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(bgBrush)
            .border(1.dp, borderBrush, CircleShape)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                fontSize = if (title.length > 10) 10.5.sp else 11.5.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                color = subtitleColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------- 5. „Paskutinės išlaidos“ – vienas bendras tamsaus stiklo konteineris su handle ----------

@Composable
private fun RecentExpensesGlassSheet(
    entries: List<TimelineEntry.Receipt>,
    totalCount: Int,
    today: LocalDate,
    onShowAll: () -> Unit,
    onReceiptClick: (Long) -> Unit
) {
    val gold = ForestColors.ChampagneGold

    GlassCard(
        cornerRadius = 24.dp,
        goldAccentBorder = true,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)
    ) {
        // Mažas viršutinis stiklinio konteinerio brūkšnelis (handle)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(width = 38.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
            )
        }

        // Antraštė + „Rodyti visus (...) >“
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Paskutinės išlaidos",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ForestColors.TextPrimary
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .pressScaleClickable(pressedScale = 0.94f, onClick = onShowAll)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rodyti visus ($totalCount)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = gold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = gold,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        if (entries.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = ForestColors.Mint,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Dar nėra išlaidų",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ForestColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Nuskenuokite čekį arba įveskite sąskaitą viršuje",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            entries.forEachIndexed { idx, entry ->
                if (idx > 0) {
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.10f),
                        modifier = Modifier.padding(start = 54.dp)
                    )
                }
                RecentExpenseSheetRow(
                    entry = entry,
                    today = today,
                    onClick = { onReceiptClick(entry.data.receipt.id) }
                )
            }
        }
    }
}

@Composable
private fun RecentExpenseSheetRow(
    entry: TimelineEntry.Receipt,
    today: LocalDate,
    onClick: () -> Unit
) {
    val receipt = entry.data.receipt
    val primaryCat = entry.data.resolvePrimaryCategory()
    val subtitle = remember(entry, today) {
        buildRecentExpenseSubtitle(entry, primaryCat, today)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .pressScaleClickable(pressedScale = 0.98f, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryGlassIconCircle(
            storeName = receipt.storeName,
            primaryCategory = primaryCat,
            isWithoutReceipt = receipt.isWithoutReceipt,
            size = 42.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = receipt.storeName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = ForestColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "-${Formatters.formatEur(receipt.totalAmount)}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = ForestColors.TextPrimary
        )
    }
}

private fun buildRecentExpenseSubtitle(
    entry: TimelineEntry.Receipt,
    primaryCategory: String,
    today: LocalDate
): String {
    val receipt = entry.data.receipt
    val firstItem = entry.data.items.firstOrNull()
    val timeStr = runCatching {
        Instant.ofEpochMilli(receipt.createdAt)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(TIME_HH_MM)
    }.getOrNull()

    val dateTimeLabel = when (entry.date) {
        today -> if (timeStr != null) "Šiandien $timeStr" else "Šiandien"
        today.minusDays(1) -> if (timeStr != null) "Vakar $timeStr" else "Vakar"
        else -> Formatters.formatShortDate(entry.date)
    }

    if (receipt.isWithoutReceipt && firstItem != null) {
        val rawName = firstItem.name.trim()
        if (rawName.contains("(D:") && rawName.contains("/ N:")) {
            val kwhPrefix = rawName.substringBefore("(").trim()
            return "2 zonos · $kwhPrefix"
        }
        if (firstItem.packageSize != null && firstItem.packageSize > 0.0 && !firstItem.baseUnit.isNullOrBlank()) {
            val qtyStr = "${Formatters.formatQuantity(firstItem.packageSize)} ${firstItem.baseUnit}"
            return "$qtyStr · $dateTimeLabel"
        }
        if (rawName.isNotBlank() && !rawName.equals(receipt.storeName, ignoreCase = true)) {
            return "$rawName · $dateTimeLabel"
        }
    }

    return "$primaryCategory · $dateTimeLabel"
}

// ---------- Pranešimų ir įspėjimų dialogas (viršutinis varpelis) ----------

@Composable
private fun NotificationsCenterDialog(
    limitAlerts: List<CategoryLimitAlert>,
    dueRecurringCount: Int,
    pendingQueueCount: Int,
    isProcessingQueue: Boolean,
    showBackupReminder: Boolean,
    onOpenRecurringConfirm: () -> Unit,
    onAnalyzeQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val hasAny = limitAlerts.isNotEmpty() || dueRecurringCount > 0 || pendingQueueCount > 0 || showBackupReminder

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForestColors.Card,
        title = {
            Text(
                text = "Pranešimai ir priminimai",
                fontWeight = FontWeight.Bold,
                color = ForestColors.TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!hasAny) {
                    Text(
                        text = "Naujų įspėjimų ar priminimų šiuo metu nėra. Biudžetas atrodo tvarkingai!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ForestColors.TextSecondary
                    )
                }

                if (limitAlerts.isNotEmpty()) {
                    limitAlerts.forEach { alert ->
                        val accent = if (alert.isExceeded) ForestColors.Coral else ForestColors.Amber
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${alert.categoryName} (${alert.percent} %)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ForestColors.TextPrimary
                                )
                                Text(
                                    text = "${Formatters.formatEur(alert.spent)} / ${Formatters.formatEur(alert.limit)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accent
                                )
                            }
                        }
                    }
                }

                if (dueRecurringCount > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ForestColors.Emerald.copy(alpha = 0.14f))
                            .border(1.dp, ForestColors.Emerald.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenRecurringConfirm)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Repeat,
                            contentDescription = null,
                            tint = ForestColors.Mint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Patvirtinti šio mėnesio pastovias išlaidas ($dueRecurringCount)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ForestColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (pendingQueueCount > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ForestColors.Amber.copy(alpha = 0.14f))
                            .border(1.dp, ForestColors.Amber.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .clickable(enabled = !isProcessingQueue, onClick = onAnalyzeQueue)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isProcessingQueue) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = ForestColors.Amber
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.ScheduleSend,
                                contentDescription = null,
                                tint = ForestColors.Amber,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isProcessingQueue) {
                                "Analizuojami laukiantys čekiai…"
                            } else {
                                "Laukia DI analizės: $pendingQueueCount (paspauskite)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ForestColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (showBackupReminder) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ForestColors.Amber.copy(alpha = 0.12f))
                            .border(1.dp, ForestColors.Amber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenSettings)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = ForestColors.Amber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Paskutinė atsarginė kopija daryta prieš 30+ d. – atidaryti nustatymus",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenSettings) {
                Text("Nustatymai", color = ForestColors.Mint, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Uždaryti", color = ForestColors.TextSecondary)
            }
        }
    )
}

// ---------- Pastovių išlaidų patvirtinimo dialogas ----------

@Composable
private fun RecurringExpensesConfirmDialog(
    items: List<RecurringConfirmItem>,
    onConfirm: (List<RecurringConfirmItem>) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedMap = remember(items) {
        mutableStateMapOf<Long, Boolean>().apply {
            items.forEach { put(it.entry.id, true) }
        }
    }
    val amountTextMap = remember(items) {
        mutableStateMapOf<Long, String>().apply {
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

// ---------- Pagalbinės skaičiavimo funkcijos ----------

private fun computeBudgetPaceSeries(
    dayGroups: List<lt.cekiukas.app.ui.DayGroup>,
    periodStart: LocalDate,
    periodEnd: LocalDate,
    today: LocalDate
): List<Float> {
    val spentByDate = dayGroups.associate { it.date to it.expenseTotal }
    val endCap = when {
        today.isBefore(periodStart) -> periodStart
        today.isAfter(periodEnd) -> periodEnd
        else -> today
    }
    val totalDays = (ChronoUnit.DAYS.between(periodStart, endCap).toInt() + 1).coerceIn(1, 31)
    if (totalDays <= 1) {
        val v = spentByDate[periodStart]?.toFloat() ?: 0f
        return if (v > 0f) listOf(0f, v * 0.4f, v * 0.75f, v) else listOf(0.15f, 0.24f, 0.19f, 0.30f, 0.26f)
    }

    // Sukuriame ~8-12 tolygiai paskirstytų kaupiamųjų išlaidų taškų sklandžiai Bezier kreivei
    val bucketCount = minOf(10, totalDays)
    val cumulative = mutableListOf<Float>()
    var running = 0.0
    var cursorDay = 0
    for (b in 0 until bucketCount) {
        val targetDay = ((b + 1) * totalDays) / bucketCount
        while (cursorDay < targetDay) {
            val d = periodStart.plusDays(cursorDay.toLong())
            running += spentByDate[d] ?: 0.0
            cursorDay++
        }
        cumulative.add(running.toFloat())
    }
    return if (cumulative.all { it == 0f }) {
        listOf(0.14f, 0.22f, 0.18f, 0.28f, 0.24f, 0.32f)
    } else {
        cumulative
    }
}

private fun computeAiInsightText(
    allReceipts: List<ReceiptWithItems>,
    periodStart: LocalDate,
    periodEnd: LocalDate
): String {
    if (allReceipts.isEmpty()) {
        return "DI įžvalga: Nuskenuokite pirmą čekį – pateiksiu asmenines išlaidų įžvalgas"
    }

    val prevStart = periodStart.minusMonths(1)
    val prevEnd = periodEnd.minusMonths(1)
    val prevMonthAcc = LITHUANIAN_MONTHS_ACCUSATIVE[(prevStart.monthValue - 1).coerceIn(0, 11)]

    val currentByCat = mutableMapOf<String, Double>()
    val prevByCat = mutableMapOf<String, Double>()
    var currentTotal = 0.0

    allReceipts.forEach { rwi ->
        val d = runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrNull() ?: return@forEach
        val inCurrent = !d.isBefore(periodStart) && !d.isAfter(periodEnd)
        val inPrev = !d.isBefore(prevStart) && !d.isAfter(prevEnd)
        if (!inCurrent && !inPrev) return@forEach

        val cat = rwi.resolvePrimaryCategory()
        if (inCurrent) {
            currentByCat[cat] = (currentByCat[cat] ?: 0.0) + rwi.receipt.totalAmount
            currentTotal += rwi.receipt.totalAmount
        }
        if (inPrev) {
            prevByCat[cat] = (prevByCat[cat] ?: 0.0) + rwi.receipt.totalAmount
        }
    }

    // Palyginame didžiausią kategoriją su praėjusiu mėnesiu
    val topCurrent = currentByCat.maxByOrNull { it.value }
    if (topCurrent != null) {
        val catName = topCurrent.key
        val currAmt = topCurrent.value
        val prevAmt = prevByCat[catName] ?: 0.0
        if (prevAmt > 5.0) {
            val pct = (((currAmt - prevAmt) / prevAmt) * 100.0).roundToInt()
            val catDative = when (catName) {
                CategoryCatalog.MAISTAS -> "Maistui"
                CategoryCatalog.BUSTAS_IR_KOMUNALINES -> "Komunaliniams"
                CategoryCatalog.KURAS_IR_SILDYMAS -> "Kurui ir šildymui"
                CategoryCatalog.DEGALAI -> "Degalams"
                else -> "Kategorijai „$catName“"
            }
            return when {
                pct <= -3 -> "DI įžvalga: $catDative ${abs(pct)} % mažiau nei $prevMonthAcc"
                pct >= 3 -> "DI įžvalga: $catDative +$pct % daugiau nei $prevMonthAcc"
                else -> "DI įžvalga: $catDative išlaidos stabilios kaip $prevMonthAcc"
            }
        }
        if (currentTotal > 0.0) {
            val share = ((currAmt / currentTotal) * 100.0).roundToInt()
            return "DI įžvalga: Didžiausia mėnesio dalis – $catName ($share %)"
        }
    }

    return "DI įžvalga: Išsaugota ${allReceipts.size} įrašų – palieskite pilnai analizei"
}

/**
 * Iš lietuviškos balso frazės (pvz. „Kava 4,50 €“ arba „Turgus 18“) ištraukia sumą ir pastabą.
 */
private fun parseSpokenExpense(spoken: String): Pair<String, String> {
    val amountRegex = Regex("""(\d+(?:[.,]\d{1,2})?)""")
    val match = amountRegex.findAll(spoken).lastOrNull()
    val amountStr = match?.groupValues?.getOrNull(1)?.replace('.', ',').orEmpty()
    val cleanedNote = spoken
        .replace(amountRegex, "")
        .replace(Regex("""(?i)\b(eurai|eurų|eurus|euras|eur|€)\b"""), "")
        .replace("€", "")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .replaceFirstChar { it.uppercase() }
    return cleanedNote to amountStr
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
