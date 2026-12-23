package lt.cekiukas.app.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.ui.BasketCompositionStats
import lt.cekiukas.app.ui.CategoryMoMRow
import lt.cekiukas.app.ui.DiscountsLoyaltyStats
import lt.cekiukas.app.ui.InflationSource
import lt.cekiukas.app.ui.InflationStats
import lt.cekiukas.app.ui.MonthlySpendingStats
import lt.cekiukas.app.ui.SixMonthCashflowStats
import lt.cekiukas.app.ui.StatisticsUiState
import lt.cekiukas.app.ui.StatsRange
import lt.cekiukas.app.ui.StoreSpendingStats
import lt.cekiukas.app.ui.StoreSummary
import lt.cekiukas.app.ui.YearlyMonthBar
import lt.cekiukas.app.ui.components.AutoResizeAmountText
import lt.cekiukas.app.ui.components.CategoryIconCircle
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.components.GlassCard
import lt.cekiukas.app.ui.components.LocalParallaxTilt
import lt.cekiukas.app.ui.components.ScreenHeader
import lt.cekiukas.app.ui.components.StoreLogoAvatar
import lt.cekiukas.app.ui.components.pressScaleClickable
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Ryški, kontrastinga, tarpusavyje aiškiai atskiriama 8 spalvų grafikų paletė
 * (kategorijų juostoms, parduotuvių žiedui, krepšelio sudėčiai ir lojalumo juostelėms).
 */
private val VIVID_CHART_PALETTE = listOf(
    Color(0xFF3B82F6), // 1. Elektrinė mėlyna
    Color(0xFFF97316), // 2. Ryški oranžinė / gintarinė
    Color(0xFF10B981), // 3. Smaragdinė žalia
    Color(0xFFA855F7), // 4. Ryški violetinė
    Color(0xFFEF4444), // 5. Koralinė raudona
    Color(0xFFEAB308), // 6. Šilta geltona / auksas
    Color(0xFF06B6D4), // 7. Ryški turkio / žydra
    Color(0xFFEC4899)  // 8. Avietinė / rožinė
)

private val CASHFLOW_INCOME_EMERALD = Color(0xFF10B981)
private val CASHFLOW_EXPENSE_ORANGE = Color(0xFFF97316)
private val CASHFLOW_NET_CYAN = Color(0xFF38BDF8)

private val EMERALD_BRIGHT = Color(0xFF34D399)
private val GOLD_LIGHT = Color(0xFFF3D999)
private val GOLD_MAIN = Color(0xFFE6C27A)

private val ANALYTICS_TABS = listOf("Apžvalga", "Kategorijos", "Parduotuvės", "Lojalumas")

/**
 * Ekranas „Statistika“ / „Analizė“ – 4 braukiamos (swipe) skiltys su ryškia grafikų palete
 * virš obsidiano-smaragdo + šampaninio aukso Liquid Glass karkaso.
 * Išsaugo 100 % visų esamų blokų, duomenų, skaičiavimų ir paspaudimų logikos (be heatmap).
 */
@Composable
fun MoneyScreen(
    state: StatisticsUiState,
    allReceipts: List<ReceiptWithItems>,
    onRangeSelected: (StatsRange) -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
    onUpsertInflationItem: (id: Long, name: String, basePrice: Double, currentPrice: Double, monthlyQty: Double) -> Unit,
    onDeleteInflationItem: (Long) -> Unit,
    onSaveExpectedInflation: (Double?) -> Unit,
    onReceiptClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { ANALYTICS_TABS.size })

    var showInflationBasket by remember { mutableStateOf(false) }
    var showPeriodDatePicker by remember { mutableStateOf(false) }
    var storeDialogTarget by remember { mutableStateOf<StoreSummary?>(null) }

    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val tilt = LocalParallaxTilt.current
    val maxCardShiftPx = with(LocalDensity.current) { 4.dp.toPx() }
    val subtleParallaxMod = Modifier.graphicsLayer {
        translationX = -tilt.x * maxCardShiftPx
        translationY = -tilt.y * maxCardShiftPx
    }

    // Sklandi 700 ms grafikų atsiradimo animacija perjungus režimą, laikotarpį ar skiltį
    val chartRevealAnim = remember(state.range, state.periodLabel, pagerState.currentPage) { Animatable(0f) }
    LaunchedEffect(state.range, state.periodLabel, pagerState.currentPage) {
        chartRevealAnim.snapTo(0f)
        chartRevealAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
        )
    }
    val revealProgress = chartRevealAnim.value

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Viršutinė valdymo zona: Antraštė -> Mėnuo|Metai -> Datos perjungiklis -> 4 braukiamos skiltys
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ScreenHeader(title = strings.statsTitle)

            RangeSegmentedPill(
                selected = state.range,
                onSelect = onRangeSelected,
                modifier = subtleParallaxMod
            )

            GlassPeriodPillSwitcher(
                label = state.periodLabel,
                showArrows = state.range != StatsRange.ALL,
                onPrevious = onPreviousPeriod,
                onNext = onNextPeriod,
                onDateClick = { showPeriodDatePicker = true }
            )

            AnalyticsSwipeTabsBar(
                tabs = ANALYTICS_TABS,
                selectedIndex = pagerState.currentPage,
                onSelectTab = { index ->
                    coroutineScope.launch { pagerState.animateScrollToPage(index) }
                }
            )
        }

        // 4 braukiamos (HorizontalPager) skiltys su pilnu duomenų išsaugojimu
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            beyondViewportPageCount = 1
        ) { page ->
            val pagePadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 120.dp + navBarBottomPadding
            )

            when (page) {
                // 1 skiltis – „Apžvalga“
                0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = pagePadding,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "card_inflation") {
                        InflationCard(
                            stats = state.inflation,
                            revealProgress = revealProgress,
                            onOpenBasket = { showInflationBasket = true },
                            modifier = subtleParallaxMod
                        )
                    }

                    item(key = "card_spending") {
                        MonthlySpendingCard(
                            range = state.range,
                            stats = state.spending,
                            revealProgress = revealProgress
                        )
                    }

                    if (state.range == StatsRange.YEAR && state.yearlyBars.isNotEmpty()) {
                        item(key = "card_yearly_chart") {
                            YearlyBarChartCard(
                                bars = state.yearlyBars,
                                revealProgress = revealProgress,
                                modifier = subtleParallaxMod
                            )
                        }
                    }

                    item(key = "card_cashflow") {
                        SixMonthCashflowCard(
                            stats = state.cashflow6m,
                            revealProgress = revealProgress
                        )
                    }
                }

                // 2 skiltis – „Kategorijos“
                1 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = pagePadding,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (state.categorySpendingMoM.isNotEmpty()) {
                        item(key = "card_category_mom") {
                            CategoryMoMCard(
                                rows = state.categorySpendingMoM,
                                showComparison = state.range != StatsRange.ALL,
                                revealProgress = revealProgress
                            )
                        }
                    } else {
                        item(key = "card_category_empty") {
                            GlassCard(
                                cornerRadius = 22.dp,
                                contentPadding = PaddingValues(18.dp)
                            ) {
                                Text(
                                    text = "Išlaidos pagal kategorijas",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ForestColors.TextPrimary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Šiuo laikotarpiu kategorijų išlaidų dar nėra.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ForestColors.TextSecondary
                                )
                            }
                        }
                    }

                    if (state.showBasketComposition) {
                        item(key = "card_basket") {
                            BasketCompositionCard(
                                stats = state.basket,
                                revealProgress = revealProgress
                            )
                        }
                    }
                }

                // 3 skiltis – „Parduotuvės“
                2 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = pagePadding,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "card_stores") {
                        StoreSpendingCard(
                            stats = state.stores,
                            totalRealDiscounts = state.discountsLoyalty.totalDiscountSaved + state.discountsLoyalty.totalLoyaltyUsed,
                            revealProgress = revealProgress,
                            onStoreClick = { store -> storeDialogTarget = store }
                        )
                    }
                }

                // 4 skiltis – „Lojalumas“
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = pagePadding,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "card_discounts") {
                        DiscountsLoyaltyCard(
                            stats = state.discountsLoyalty,
                            revealProgress = revealProgress
                        )
                    }
                }
            }
        }
    }

    if (showInflationBasket) {
        InflationBasketDialog(
            stats = state.inflation,
            allReceipts = allReceipts,
            onUpsertItem = onUpsertInflationItem,
            onDeleteItem = onDeleteInflationItem,
            onSaveExpectedPercent = onSaveExpectedInflation,
            onDismiss = { showInflationBasket = false }
        )
    }

    if (showPeriodDatePicker) {
        ForestDatePickerDialog(
            initialDate = state.periodStart,
            onDateSelected = { picked ->
                showPeriodDatePicker = false
                onJumpToDate(picked)
            },
            onDismiss = { showPeriodDatePicker = false }
        )
    }

    // Parduotuvės čekių sąrašo dialogas
    storeDialogTarget?.let { store ->
        AlertDialog(
            onDismissRequest = { storeDialogTarget = null },
            containerColor = ForestColors.Card,
            title = {
                Text(
                    text = "${store.storeName} (${formatKartai(store.tripCount)})",
                    color = ForestColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(store.receipts, key = { it.receipt.id }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    storeDialogTarget = null
                                    onReceiptClick(entry.receipt.id)
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = Formatters.formatDateLt(entry.receipt.dateIso),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ForestColors.TextPrimary
                                )
                                Text(
                                    text = "${entry.items.size} prek.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ForestColors.TextSecondary
                                )
                            }
                            AutoResizeAmountText(
                                text = Formatters.formatEur(entry.receipt.totalAmount),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ForestColors.TextPrimary,
                                modifier = Modifier.wrapContentWidth()
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = ForestColors.ChampagneGold
                            )
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.09f))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { storeDialogTarget = null }) {
                    Text(strings.close, color = ForestColors.ChampagneGold, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

// ---------- 4 braukiamų skilčių juosta (Apžvalga · Kategorijos · Parduotuvės · Lojalumas) ----------

@Composable
private fun AnalyticsSwipeTabsBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit
) {
    val gold = ForestColors.ChampagneGold
    val emerald = ForestColors.Emerald
    val isDark = ForestColors.IsDark

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(CircleShape)
                .background(if (isDark) Color(0xFF0A1912).copy(alpha = 0.80f) else Color(0xEEFFFFFF))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color(0xFFFFF3D6).copy(alpha = 0.28f),
                            gold.copy(alpha = 0.25f),
                            emerald.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.06f)
                        )
                    ),
                    shape = CircleShape
                )
                .padding(3.dp)
        ) {
            val tabCount = tabs.size.coerceAtLeast(1)
            val tabWidth = maxWidth / tabCount.toFloat()
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "analyticsTabSlide"
            )

            // Švytinti smaragdinė aktyvi kapsulė
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF2ED188), Color(0xFF059669))
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.45f), Color(0xFF6EE7B7).copy(alpha = 0.30f))
                        ),
                        shape = CircleShape
                    )
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { idx, title ->
                    val active = idx == selectedIndex
                    val textColor by animateColorAsState(
                        targetValue = if (active) Color.White else ForestColors.TextSecondary,
                        label = "analyticsTabColor_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .pressScaleClickable(pressedScale = 0.96f) { onSelectTab(idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 4 mini taškeliai + subtilus užrašas „Braukite tarp skilčių (X iš 4)“
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(tabs.size) { idx ->
                    val active = idx == selectedIndex
                    val dotColor by animateColorAsState(
                        targetValue = if (active) gold else Color.White.copy(alpha = 0.22f),
                        label = "tabDot_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .size(width = if (active) 14.dp else 5.dp, height = 4.5.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
            Text(
                text = "Braukite tarp skilčių (${selectedIndex + 1} iš ${tabs.size})",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = ForestColors.TextSecondary.copy(alpha = 0.82f)
            )
        }
    }
}

// ---------- Stiklinė „Mėnuo | Metai“ kapsulė su slenkančiu smaragdiniu indikatoriumi ----------

@Composable
private fun RangeSegmentedPill(
    selected: StatsRange,
    onSelect: (StatsRange) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val emerald = ForestColors.Emerald
    val gold = ForestColors.ChampagneGold
    val isDark = ForestColors.IsDark
    val isYearSelected = selected == StatsRange.YEAR

    val options = listOf(
        StatsRange.MONTH to strings.rangeMonth,
        StatsRange.YEAR to strings.rangeYear
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(CircleShape)
            .background(
                if (isDark) Color(0xFF0A1912).copy(alpha = 0.78f) else Color(0xEEFFFFFF)
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFF3D6).copy(alpha = 0.34f),
                        gold.copy(alpha = 0.28f),
                        emerald.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                shape = CircleShape
            )
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / 2f
        val indicatorOffset by animateDpAsState(
            targetValue = if (isYearSelected) segmentWidth else 0.dp,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "rangeSlideOffset"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFF2ED188), Color(0xFF059669))
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.45f),
                            Color(0xFF6EE7B7).copy(alpha = 0.28f)
                        )
                    ),
                    shape = CircleShape
                )
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEach { (range, label) ->
                val active = (range == StatsRange.YEAR && isYearSelected) ||
                    (range == StatsRange.MONTH && !isYearSelected)
                val textColor by animateColorAsState(
                    targetValue = if (active) Color.White else ForestColors.TextSecondary,
                    label = "rangeLabelColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .pressScaleClickable(pressedScale = 0.96f) { onSelect(range) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ---------- Kompaktiškas stiklinis datos perjungiklis < ... > ----------

@Composable
private fun GlassPeriodPillSwitcher(
    label: String,
    showArrows: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDateClick: () -> Unit
) {
    val currentPrev by rememberUpdatedState(onPrevious)
    val currentNext by rememberUpdatedState(onNext)
    val swipeThresholdPx = with(LocalDensity.current) { 44.dp.toPx() }
    val gold = ForestColors.ChampagneGold
    val emerald = ForestColors.Emerald
    val isDark = ForestColors.IsDark

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (isDark) Color(0xFF0C1D16).copy(alpha = 0.72f) else Color(0xEEFFFFFF)
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFFFF3D6).copy(alpha = if (isDark) 0.30f else 0.20f),
                            gold.copy(alpha = 0.28f),
                            emerald.copy(alpha = 0.25f)
                        )
                    ),
                    shape = CircleShape
                )
                .then(
                    if (showArrows) {
                        Modifier.pointerInput(swipeThresholdPx) {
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
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showArrows) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .pressScaleClickable(pressedScale = 0.88f, onClick = onPrevious),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Ankstesnis laikotarpis",
                        tint = gold,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .pressScaleClickable(pressedScale = 0.95f, onClick = onDateClick)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Pasirinkti datą kalendoriuje",
                    tint = ForestColors.Mint,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = ForestColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showArrows) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .pressScaleClickable(pressedScale = 0.88f, onClick = onNext),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Kitas laikotarpis",
                        tint = gold,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private const val FILTER_ALL_CATEGORIES = "Visos"
private const val FILTER_HEATING_FUEL = "Šildymas / Kuras"

// ---------- 1 SKILTIS (APŽVALGA): Metų išlaidos („Metai“ režime) ----------

@Composable
private fun YearlyBarChartCard(
    bars: List<YearlyMonthBar>,
    revealProgress: Float,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(FILTER_ALL_CATEGORIES) }
    var selectedBarIndex by remember(bars.size) { mutableStateOf(bars.lastIndex.coerceAtLeast(0)) }

    val availableCategories = remember(bars) {
        val dynamicCats = bars.flatMap { it.byCategory.keys }.distinct().sorted()
        val hasHeating = bars.any { it.heatingFuelAmount > 0.0 }
        buildList {
            add(FILTER_ALL_CATEGORIES)
            if (CategoryCatalog.MAISTAS in dynamicCats) add(CategoryCatalog.MAISTAS)
            if (CategoryCatalog.BUSTAS_IR_KOMUNALINES in dynamicCats) add(CategoryCatalog.BUSTAS_IR_KOMUNALINES)
            if (hasHeating) add(FILTER_HEATING_FUEL)
            dynamicCats.forEach { cat ->
                if (cat !in this) add(cat)
            }
        }
    }

    val barValues = remember(bars, selectedCategory) {
        bars.map { bar ->
            when (selectedCategory) {
                FILTER_ALL_CATEGORIES -> bar.totalAmount
                FILTER_HEATING_FUEL -> bar.heatingFuelAmount
                else -> bar.byCategory[selectedCategory] ?: 0.0
            }
        }
    }

    val selectedCatIdx = availableCategories.indexOf(selectedCategory).coerceAtLeast(0)
    val accentColor = if (selectedCategory == FILTER_ALL_CATEGORIES) {
        VIVID_CHART_PALETTE[0] // Elektrinė mėlyna
    } else {
        VIVID_CHART_PALETTE[selectedCatIdx % VIVID_CHART_PALETTE.size]
    }

    val totalSum = barValues.sum()
    val nonZeroMonths = barValues.count { it > 0.0 }.coerceAtLeast(1)
    val avgMonthly = totalSum / nonZeroMonths
    val maxVal = (barValues.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val safeSelectedIdx = selectedBarIndex.coerceIn(0, (bars.size - 1).coerceAtLeast(0))
    val gold = ForestColors.ChampagneGold

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        goldAccentBorder = true,
        contentPadding = PaddingValues(14.dp)
    ) {
        Text(
            text = "Metų išlaidos (${bars.size} mėn.)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ForestColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        AutoResizeAmountText(
            text = "Vid. per mėn.: ${Formatters.formatEur(avgMonthly)} · Iš viso: ${Formatters.formatEur(totalSum)}",
            style = MaterialTheme.typography.bodySmall,
            color = ForestColors.TextSecondary,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Stiklinės filtrų kapsulės su unikaliomis ryškiomis spalvomis
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            availableCategories.forEachIndexed { idx, cat ->
                val active = selectedCategory == cat
                val chipAccent = if (cat == FILTER_ALL_CATEGORIES) VIVID_CHART_PALETTE[0] else VIVID_CHART_PALETTE[idx % VIVID_CHART_PALETTE.size]
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (active) chipAccent.copy(alpha = 0.88f)
                            else Color(0xFF0B1C14).copy(alpha = 0.65f)
                        )
                        .border(
                            width = 1.dp,
                            color = if (active) Color.White.copy(alpha = 0.55f) else chipAccent.copy(alpha = 0.35f),
                            shape = CircleShape
                        )
                        .pressScaleClickable(pressedScale = 0.94f) { selectedCategory = cat }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = cat,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) Color.White else ForestColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (bars.isNotEmpty()) {
            val chosenBar = bars[safeSelectedIdx]
            val chosenAmt = barValues[safeSelectedIdx]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF07140E).copy(alpha = 0.66f))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = chosenBar.fullLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ForestColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                AutoResizeAmountText(
                    text = Formatters.formatEur(chosenAmt),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .widthIn(max = 124.dp)
                        .wrapContentWidth(Alignment.End)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val chartHeight = 156.dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
        ) {
            if (avgMonthly > 0.0) {
                val avgFraction = (avgMonthly / maxVal).toFloat().coerceIn(0.05f, 0.95f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val y = size.height * (1f - avgFraction)
                    drawLine(
                        color = gold.copy(alpha = 0.78f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                bars.forEachIndexed { idx, _ ->
                    val amount = barValues[idx]
                    val targetFraction = ((amount / maxVal).toFloat().coerceIn(0f, 1f) * revealProgress)
                        .coerceAtLeast(if (amount > 0.0) 0.06f * revealProgress else 0.02f)
                    val animFraction by animateFloatAsState(
                        targetValue = targetFraction,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "yearBar$idx"
                    )
                    val isSelected = idx == safeSelectedIdx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pressScaleClickable(pressedScale = 0.95f) { selectedBarIndex = idx },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val barW = size.width * 0.76f
                            val barLeft = (size.width - barW) / 2f
                            val barH = (size.height * animFraction).coerceAtLeast(2.dp.toPx())
                            val barTop = size.height - barH
                            val cr = CornerRadius(8.dp.toPx(), 8.dp.toPx())

                            if (isSelected && amount > 0.0) {
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            accentColor.copy(alpha = 0.42f),
                                            accentColor.copy(alpha = 0.14f),
                                            Color.Transparent
                                        ),
                                        startY = (barTop - 8.dp.toPx()).coerceAtLeast(0f),
                                        endY = size.height
                                    ),
                                    topLeft = Offset((barLeft - 3.dp.toPx()).coerceAtLeast(0f), (barTop - 4.dp.toPx()).coerceAtLeast(0f)),
                                    size = Size((barW + 6.dp.toPx()).coerceAtMost(size.width), (barH + 4.dp.toPx()).coerceAtMost(size.height)),
                                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                )
                            }

                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = when {
                                        isSelected -> listOf(
                                            accentColor.copy(alpha = 0.98f),
                                            accentColor.copy(alpha = 0.72f),
                                            accentColor.copy(alpha = 0.28f)
                                        )
                                        amount > 0.0 -> listOf(
                                            accentColor.copy(alpha = 0.68f),
                                            accentColor.copy(alpha = 0.36f),
                                            accentColor.copy(alpha = 0.14f)
                                        )
                                        else -> listOf(Color.White.copy(alpha = 0.08f), Color.Transparent)
                                    },
                                    startY = barTop,
                                    endY = size.height
                                ),
                                topLeft = Offset(barLeft, barTop),
                                size = Size(barW, barH),
                                cornerRadius = cr
                            )

                            if (amount > 0.0) {
                                drawLine(
                                    color = if (isSelected) Color.White else accentColor.copy(alpha = 0.95f),
                                    start = Offset(barLeft + 4.dp.toPx(), barTop + 1.dp.toPx()),
                                    end = Offset(barLeft + barW - 4.dp.toPx(), barTop + 1.dp.toPx()),
                                    strokeWidth = if (isSelected) 2.2.dp.toPx() else 1.5.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            bars.forEachIndexed { idx, bar ->
                val isSelected = idx == safeSelectedIdx
                Text(
                    text = bar.shortLabel,
                    fontSize = 10.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) accentColor else ForestColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .weight(1f)
                        .pressScaleClickable(pressedScale = 0.92f) { selectedBarIndex = idx }
                )
            }
        }
    }
}

// ---------- 1 SKILTIS (APŽVALGA): Mano infliacija ----------

@Composable
private fun InflationCard(
    stats: InflationStats,
    revealProgress: Float,
    onOpenBasket: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val gold = ForestColors.ChampagneGold
    val emerald = ForestColors.Emerald
    val mint = ForestColors.Mint

    val displayPercent: Double? = when {
        stats.hasDisplayableInflation -> stats.headlinePercent
        stats.officialInflationPercent != null -> stats.officialInflationPercent
        else -> null
    }
    val gaugeCenterText = displayPercent?.let { pct ->
        if (stats.hasDisplayableInflation) formatSignedPercent(pct)
        else "${Formatters.formatCleanPercentLt(pct)} %"
    } ?: "—"

    val gaugeSweepFraction = remember(displayPercent) {
        val v = abs(displayPercent ?: 0.0).toFloat()
        if (displayPercent == null) 0.14f else (v / 15f).coerceIn(0.18f, 1f)
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onOpenBasket,
        cornerRadius = 22.dp,
        goldAccentBorder = true,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.cardInflationTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ForestColors.TextPrimary
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Atidaryti infliacijos krepšelį",
                tint = gold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(width = 114.dp, height = 104.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 9.dp.toPx()
                    val glowW = 16.dp.toPx()
                    val pad = 10.dp.toPx()
                    val diameter = (size.width - pad * 2f).coerceAtMost(size.height * 1.15f)
                    val topLeft = Offset((size.width - diameter) / 2f, pad)
                    val arcSize = Size(diameter, diameter)

                    val startAngle = 155f
                    val fullSweep = 230f
                    val activeSweep = fullSweep * gaugeSweepFraction * revealProgress

                    drawArc(
                        color = Color.White.copy(alpha = 0.09f),
                        startAngle = startAngle,
                        sweepAngle = fullSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    if (activeSweep > 1f) {
                        drawArc(
                            brush = Brush.horizontalGradient(
                                colors = listOf(mint.copy(alpha = 0.28f), gold.copy(alpha = 0.30f))
                            ),
                            startAngle = startAngle,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = glowW, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.horizontalGradient(
                                colors = listOf(EMERALD_BRIGHT, GOLD_MAIN, GOLD_LIGHT)
                            ),
                            startAngle = startAngle,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(86.dp)
                        .padding(top = 12.dp)
                ) {
                    AutoResizeAmountText(
                        text = gaugeCenterText,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = gold,
                        textAlign = TextAlign.Center,
                        maxFontSize = 20.sp,
                        minFontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Krepšelio pokytis",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = ForestColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (!stats.hasDisplayableInflation) {
                    val official = stats.officialInflationPercent
                    if (official != null) {
                        val officialText = Formatters.formatCleanPercentLt(official)
                        val theoMonthly = stats.officialMonthlyImpactEur ?: 0.0
                        val theoYearly = stats.officialYearlyImpactEur ?: 0.0
                        AutoResizeAmountText(
                            text = "Oficiali metinė: $officialText %",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.TextPrimary,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (stats.monthlyExpenseBase > 0.0) {
                            AutoResizeAmountText(
                                text = "Poveikis: ${formatSignedEurAmount(theoMonthly)}/mėn.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = gold,
                                modifier = Modifier.fillMaxWidth()
                            )
                            AutoResizeAmountText(
                                text = "(${formatSignedEurAmount(theoYearly)}/metus)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ForestColors.TextSecondary,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Text(
                            text = strings.needMoreReceipts,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.TextPrimary
                        )
                        Text(
                            text = "Lyginamos tos pačios prekės tarp laikotarpių arba jūsų įvestas krepšelis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextSecondary
                        )
                    }
                } else {
                    val monthly = stats.monthlyImpactEur ?: 0.0
                    val yearly = stats.yearlyImpactEur ?: 0.0
                    val impactColor = if (monthly > 0.0) gold else mint
                    AutoResizeAmountText(
                        text = "Poveikis: ${formatSignedEurAmount(monthly)}/mėn.",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = impactColor,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AutoResizeAmountText(
                        text = "(${formatSignedEurAmount(yearly)}/metus)",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val official = stats.officialInflationPercent
                    val deltaPp = stats.officialDeltaPp
                    if (official != null && deltaPp != null) {
                        val officialFormatted = Formatters.formatCleanPercentLt(official)
                        val deltaFormatted = formatOneDecimal(abs(deltaPp))
                        val (compText, compColor) = when {
                            deltaPp > 0.0 -> "Oficiali: $officialFormatted % (+$deltaFormatted p. p.)" to gold
                            deltaPp < 0.0 -> "Oficiali: $officialFormatted % (-$deltaFormatted p. p.)" to mint
                            else -> "Oficiali: $officialFormatted % (sutampa)" to mint
                        }
                        AutoResizeAmountText(
                            text = compText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = compColor,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    val sourceNote = when (stats.source) {
                        InflationSource.USER_BASKET ->
                            "Krepšelis (${stats.basketItems.size} prek.): ${Formatters.formatEur(stats.basketOldMonthlyTotal)} → ${Formatters.formatEur(stats.basketNewMonthlyTotal)}"
                        InflationSource.EXPECTED_PERCENT ->
                            "Nuo ${Formatters.formatEur(stats.monthlyExpenseBase)}/mėn."
                        InflationSource.AUTO_RECEIPTS ->
                            "Palyginta ${stats.matchedProductCount} sutampančių prekių"
                        InflationSource.INSUFFICIENT_DATA -> ""
                    }
                    if (sourceNote.isNotEmpty()) {
                        Text(
                            text = sourceNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = ForestColors.TextSecondary
                        )
                    }
                }

                val totalSegments = stats.minRequired.coerceAtLeast(5)
                val filledCount = if (stats.source == InflationSource.USER_BASKET) {
                    stats.basketItems.size.coerceIn(0, totalSegments)
                } else {
                    stats.matchedProductCount.coerceIn(0, totalSegments)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Krepšelis: $filledCount/$totalSegments prekių",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = ForestColors.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (step in 1..totalSegments) {
                        val isFilled = step <= filledCount
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isFilled) {
                                        Brush.horizontalGradient(listOf(mint, gold))
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.06f))
                                        )
                                    }
                                )
                                .border(
                                    0.6.dp,
                                    if (isFilled) gold.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.14f),
                                    CircleShape
                                )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(if (ForestColors.IsDark) Color(0xFF0A1712) else emerald.copy(alpha = 0.08f))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFFFF3D6).copy(alpha = 0.45f), gold.copy(alpha = 0.48f), emerald.copy(alpha = 0.25f))
                    ),
                    shape = CircleShape
                )
                .pressScaleClickable(pressedScale = 0.96f, onClick = onOpenBasket)
                .padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = null,
                tint = gold,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = strings.manageBasketBtn,
                style = MaterialTheme.typography.labelLarge,
                color = gold,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// ---------- 1 SKILTIS (APŽVALGA): Išleista per mėnesį / metus ----------

@Composable
private fun MonthlySpendingCard(
    range: StatsRange,
    stats: MonthlySpendingStats,
    revealProgress: Float
) {
    val strings = LocalAppStrings.current
    val mint = ForestColors.Mint

    val cardTitle = when (range) {
        StatsRange.MONTH -> strings.cardSpentMonth
        StatsRange.THREE_MONTHS -> strings.cardSpent3Months
        StatsRange.YEAR -> strings.cardSpentYear
        StatsRange.ALL -> strings.cardSpentAll
    }
    val modeLabel = if (stats.calculationModeLabel.contains("lojalum", ignoreCase = true)) {
        strings.includingLoyalty
    } else {
        strings.paidMoneyOnly
    }

    val barRatio = remember(stats.currentTotal, stats.incomeInPeriod, stats.previousTotal) {
        when {
            stats.incomeInPeriod > 0.0 -> (stats.currentTotal / stats.incomeInPeriod).toFloat().coerceIn(0.04f, 1f)
            stats.previousTotal > 0.0 -> (stats.currentTotal / max(stats.currentTotal, stats.previousTotal)).toFloat().coerceIn(0.08f, 1f)
            stats.currentTotal > 0.0 -> 0.65f
            else -> 0.04f
        }
    }

    GlassCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Text(
            text = cardTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ForestColors.TextPrimary
        )
        Text(
            text = modeLabel,
            style = MaterialTheme.typography.bodySmall,
            color = ForestColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AutoResizeAmountText(
                text = Formatters.formatEur(stats.currentTotal),
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp),
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxFontSize = 30.sp,
                minFontSize = 16.sp,
                modifier = Modifier.weight(1f)
            )
            stats.percentChange?.let { pct ->
                val isIncrease = pct > 0.0
                val pillColor = if (isIncrease) CASHFLOW_EXPENSE_ORANGE else CASHFLOW_INCOME_EMERALD
                Box(
                    modifier = Modifier
                        .widthIn(max = 92.dp)
                        .clip(CircleShape)
                        .background(pillColor.copy(alpha = 0.18f))
                        .border(1.dp, pillColor.copy(alpha = 0.50f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    AutoResizeAmountText(
                        text = "${if (pct > 0) "+" else ""}${pct.roundToInt()} %",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = pillColor,
                        modifier = Modifier.wrapContentWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (range != StatsRange.ALL) {
            AutoResizeAmountText(
                text = "${strings.prevPeriodLabel}: ${Formatters.formatEur(stats.previousTotal)}",
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.TextSecondary,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Plona kontrastinga progreso juosta (elektrinė mėlyna -> žydra -> oranžinė)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            val h = 6.dp.toPx()
            val y = (size.height - h) / 2f
            val r = CornerRadius(h / 2f, h / 2f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.08f),
                topLeft = Offset(0f, y),
                size = Size(size.width, h),
                cornerRadius = r
            )
            val fillW = (size.width * barRatio * revealProgress).coerceAtLeast(h)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(VIVID_CHART_PALETTE[0].copy(alpha = 0.36f), CASHFLOW_EXPENSE_ORANGE.copy(alpha = 0.36f))
                ),
                topLeft = Offset(0f, 0f),
                size = Size(fillW, size.height),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(VIVID_CHART_PALETTE[0], CASHFLOW_NET_CYAN, CASHFLOW_EXPENSE_ORANGE)
                ),
                topLeft = Offset(0f, y),
                size = Size(fillW, h),
                cornerRadius = r
            )
        }

        if (stats.incomeInPeriod > 0.0) {
            Spacer(modifier = Modifier.height(12.dp))
            val isPositive = stats.netBalance >= 0.0
            val balanceColor = if (isPositive) mint else VIVID_CHART_PALETTE[4]
            val balanceText = if (isPositive) {
                val pct = (stats.savingsPercent ?: 0).coerceAtLeast(0)
                "Likutis: +${Formatters.formatEur(stats.netBalance)} (sutaupyta $pct %)"
            } else {
                "Deficitas: -${Formatters.formatEur(-stats.netBalance)}"
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(balanceColor.copy(alpha = 0.14f))
                    .border(1.dp, balanceColor.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                AutoResizeAmountText(
                    text = balanceText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = balanceColor,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

// ---------- 1 SKILTIS (APŽVALGA): Pajamos (#10B981), Išlaidos (#F97316), Likutis (#38BDF8) ----------

@Composable
private fun SixMonthCashflowCard(
    stats: SixMonthCashflowStats,
    revealProgress: Float
) {
    val strings = LocalAppStrings.current
    val axisColor = Color.White.copy(alpha = 0.14f)
    var selectedIdx by remember(stats.months.size) { mutableStateOf<Int?>(null) }

    GlassCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Text(
            text = strings.cardCashflowTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ForestColors.TextPrimary
        )

        val points = stats.months
        val inspected = selectedIdx?.takeIf { it in points.indices }?.let { points[it] }
        if (inspected != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(Color(0xFF07140E).copy(alpha = 0.72f))
                    .border(1.dp, CASHFLOW_NET_CYAN.copy(alpha = 0.48f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = inspected.shortLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = CASHFLOW_NET_CYAN
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AutoResizeAmountText(
                        text = "+${Formatters.formatEur(inspected.income)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = CASHFLOW_INCOME_EMERALD,
                        modifier = Modifier.wrapContentWidth()
                    )
                    AutoResizeAmountText(
                        text = "-${Formatters.formatEur(inspected.expenses)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = CASHFLOW_EXPENSE_ORANGE,
                        modifier = Modifier.wrapContentWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (points.isEmpty()) {
            Text(
                text = "Nėra duomenų.",
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.TextSecondary
            )
        } else {
            val maxVal = max(
                points.maxOfOrNull { max(it.income, it.expenses) } ?: 0.0,
                1.0
            )

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
            ) {
                val count = points.size
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.28f).coerceAtMost(18.dp.toPx())
                val gap = 4.dp.toPx()
                val bottomY = size.height - 2.dp.toPx()
                val maxBarH = size.height - 18.dp.toPx()
                val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

                drawLine(
                    color = axisColor,
                    start = Offset(0f, bottomY),
                    end = Offset(size.width, bottomY),
                    strokeWidth = 1.dp.toPx()
                )

                val trendCoords = mutableListOf<Offset>()

                points.forEachIndexed { idx, pt ->
                    val centerX = slotWidth * idx + slotWidth / 2f
                    val incH = (((pt.income / maxVal) * maxBarH).toFloat() * revealProgress)
                        .coerceAtLeast(if (pt.income > 0) 6f * revealProgress else 0f)
                    val expH = (((pt.expenses / maxVal) * maxBarH).toFloat() * revealProgress)
                        .coerceAtLeast(if (pt.expenses > 0) 6f * revealProgress else 0f)
                    val isDimmed = selectedIdx != null && selectedIdx != idx
                    val alphaMul = if (isDimmed) 0.30f else 1f

                    // Pajamos – švytinti smaragdinė (#10B981)
                    if (incH > 1f) {
                        val incLeft = centerX - gap / 2f - barWidth
                        val incTop = bottomY - incH
                        // Glow sluoksnis
                        drawRoundRect(
                            color = CASHFLOW_INCOME_EMERALD.copy(alpha = 0.22f * alphaMul),
                            topLeft = Offset(incLeft - 2.dp.toPx(), (incTop - 2.dp.toPx()).coerceAtLeast(0f)),
                            size = Size(barWidth + 4.dp.toPx(), incH + 2.dp.toPx()),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF34D399).copy(alpha = 0.96f * alphaMul),
                                    CASHFLOW_INCOME_EMERALD.copy(alpha = 0.72f * alphaMul),
                                    Color(0xFF064E3B).copy(alpha = 0.30f * alphaMul)
                                ),
                                startY = incTop,
                                endY = bottomY
                            ),
                            topLeft = Offset(incLeft, incTop),
                            size = Size(barWidth, incH),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            color = Color(0xFFA7F3D0).copy(alpha = 0.55f * alphaMul),
                            topLeft = Offset(incLeft, incTop),
                            size = Size(barWidth, incH),
                            cornerRadius = radius,
                            style = Stroke(width = 0.9.dp.toPx())
                        )
                    }

                    // Išlaidos – ryški oranžinė / gintarinė (#F97316)
                    if (expH > 1f) {
                        val expLeft = centerX + gap / 2f
                        val expTop = bottomY - expH
                        // Glow sluoksnis
                        drawRoundRect(
                            color = CASHFLOW_EXPENSE_ORANGE.copy(alpha = 0.24f * alphaMul),
                            topLeft = Offset(expLeft - 2.dp.toPx(), (expTop - 2.dp.toPx()).coerceAtLeast(0f)),
                            size = Size(barWidth + 4.dp.toPx(), expH + 2.dp.toPx()),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFFB923C).copy(alpha = 0.96f * alphaMul),
                                    CASHFLOW_EXPENSE_ORANGE.copy(alpha = 0.75f * alphaMul),
                                    Color(0xFF7C2D12).copy(alpha = 0.30f * alphaMul)
                                ),
                                startY = expTop,
                                endY = bottomY
                            ),
                            topLeft = Offset(expLeft, expTop),
                            size = Size(barWidth, expH),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            color = Color(0xFFFED7AA).copy(alpha = 0.55f * alphaMul),
                            topLeft = Offset(expLeft, expTop),
                            size = Size(barWidth, expH),
                            cornerRadius = radius,
                            style = Stroke(width = 0.9.dp.toPx())
                        )
                    }

                    val netNormalized = ((pt.net / maxVal).toFloat() * 0.42f + 0.50f).coerceIn(0.12f, 0.92f)
                    val animatedY = bottomY - (netNormalized * maxBarH * revealProgress)
                    trendCoords.add(Offset(centerX, animatedY))
                }

                // Likučio kreivė – ryški žydra (#38BDF8) su šviečiančiais mazgais
                if (trendCoords.size >= 2) {
                    val bezier = Path().apply {
                        moveTo(trendCoords.first().x, trendCoords.first().y)
                        for (i in 0 until trendCoords.lastIndex) {
                            val p0 = trendCoords[i]
                            val p1 = trendCoords[i + 1]
                            val midX = (p0.x + p1.x) / 2f
                            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                        }
                    }
                    drawPath(
                        path = bezier,
                        color = CASHFLOW_NET_CYAN.copy(alpha = 0.32f),
                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = bezier,
                        color = CASHFLOW_NET_CYAN,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    trendCoords.forEachIndexed { idx, pt ->
                        val active = selectedIdx == idx
                        drawCircle(
                            color = CASHFLOW_NET_CYAN.copy(alpha = if (active) 0.55f else 0.32f),
                            radius = if (active) 8.dp.toPx() else 5.5.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = Color.White,
                            radius = if (active) 3.2.dp.toPx() else 2.4.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                points.forEachIndexed { idx, pt ->
                    val netInt = pt.net.roundToInt()
                    val isSelected = selectedIdx == idx
                    val netColor = when {
                        isSelected -> CASHFLOW_NET_CYAN
                        netInt > 0 -> CASHFLOW_NET_CYAN
                        netInt < 0 -> VIVID_CHART_PALETTE[4]
                        else -> ForestColors.TextSecondary
                    }
                    val netLabel = when {
                        netInt > 0 -> "+$netInt €"
                        netInt < 0 -> "$netInt €"
                        else -> "0 €"
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) CASHFLOW_NET_CYAN.copy(alpha = 0.14f) else Color.Transparent)
                            .pressScaleClickable(pressedScale = 0.94f) {
                                selectedIdx = if (selectedIdx == idx) null else idx
                            }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = pt.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) CASHFLOW_NET_CYAN else ForestColors.TextSecondary,
                            maxLines = 1
                        )
                        AutoResizeAmountText(
                            text = netLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = netColor,
                            textAlign = TextAlign.Center,
                            maxFontSize = 10.5.sp,
                            minFontSize = 8.5.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LegendSquare(color = CASHFLOW_INCOME_EMERALD, label = strings.legendIncome)
                LegendSquare(color = CASHFLOW_EXPENSE_ORANGE, label = strings.legendExpense)
                LegendSquare(color = CASHFLOW_NET_CYAN, label = "Likutis")
            }
        }
    }
}

@Composable
private fun LegendSquare(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = ForestColors.TextSecondary
        )
    }
}

// ---------- 2 SKILTIS (KATEGORIJOS): Išlaidos pagal kategorijas su unikaliomis ryškiomis spalvomis ----------

@Composable
private fun CategoryMoMCard(
    rows: List<CategoryMoMRow>,
    showComparison: Boolean,
    revealProgress: Float
) {
    val totalCatSum = remember(rows) { rows.sumOf { it.currentAmount }.coerceAtLeast(1.0) }
    val maxCatAmt = remember(rows) { (rows.maxOfOrNull { it.currentAmount } ?: 1.0).coerceAtLeast(1.0) }

    GlassCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Text(
            text = "Išlaidos pagal kategorijas",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ForestColors.TextPrimary
        )
        Text(
            text = if (showComparison) {
                "Palyginimas su praėjusiu laikotarpiu"
            } else {
                "Bendra išlaidų suma pagal kategorijas"
            },
            style = MaterialTheme.typography.bodySmall,
            color = ForestColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(14.dp))

        rows.forEachIndexed { idx, row ->
            if (idx > 0) {
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
            val barFraction = ((row.currentAmount / maxCatAmt).toFloat().coerceIn(0.05f, 1f)) * revealProgress
            val sharePct = ((row.currentAmount / totalCatSum) * 100.0).roundToInt()
            val accentColor = VIVID_CHART_PALETTE[idx % VIVID_CHART_PALETTE.size]

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f))
                            .border(1.2.dp, accentColor.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        CategoryIconCircle(
                            category = row.category,
                            size = 28.dp,
                            iconSize = 15.dp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = row.category,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ForestColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.widthIn(max = 122.dp)
                    ) {
                        AutoResizeAmountText(
                            text = Formatters.formatEur(row.currentAmount),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.End,
                            modifier = Modifier.wrapContentWidth(Alignment.End)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            AutoResizeAmountText(
                                text = "$sharePct %",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                modifier = Modifier.wrapContentWidth()
                            )
                            if (showComparison && row.percentChange != null) {
                                val rounded = row.percentChange.roundToInt()
                                val (badgeText, badgeColor) = when {
                                    rounded < 0 -> "↓$rounded %" to CASHFLOW_INCOME_EMERALD
                                    rounded > 0 -> "↑+$rounded %" to VIVID_CHART_PALETTE[4]
                                    else -> "0 %" to ForestColors.TextSecondary
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(badgeColor.copy(alpha = 0.16f))
                                        .border(0.8.dp, badgeColor.copy(alpha = 0.40f), CircleShape)
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                ) {
                                    AutoResizeAmountText(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor,
                                        maxFontSize = 10.sp,
                                        minFontSize = 9.sp,
                                        modifier = Modifier.wrapContentWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                // Švytinti tos pačios unikalios spalvos proporcijos juosta
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                ) {
                    val h = 5.dp.toPx()
                    val y = (size.height - h) / 2f
                    val r = CornerRadius(h / 2f, h / 2f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.08f),
                        topLeft = Offset(0f, y),
                        size = Size(size.width, h),
                        cornerRadius = r
                    )
                    val w = (size.width * barFraction).coerceAtLeast(h)
                    // Glow sluoksnis
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.34f),
                        topLeft = Offset(0f, 0f),
                        size = Size(w, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                    // Ryški juosta
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(accentColor, accentColor.copy(alpha = 0.78f))
                        ),
                        topLeft = Offset(0f, y),
                        size = Size(w, h),
                        cornerRadius = r
                    )
                }
            }
        }
    }
}

// ---------- 2 SKILTIS (KATEGORIJOS): Krepšelio sudėtis su ryškiomis atskiriamomis spalvomis ----------

@Composable
private fun BasketCompositionCard(
    stats: BasketCompositionStats,
    revealProgress: Float
) {
    val strings = LocalAppStrings.current
    var highlightedName by remember(stats.categories) { mutableStateOf<String?>(null) }

    GlassCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Text(
            text = strings.cardBasketTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ForestColors.TextPrimary
        )
        Text(
            text = strings.cardBasketSub,
            style = MaterialTheme.typography.bodySmall,
            color = ForestColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (stats.categories.isEmpty()) {
            Text(
                text = "Šiuo laikotarpiu maisto ar buities prekių nėra.",
                style = MaterialTheme.typography.bodyMedium,
                color = ForestColors.TextSecondary
            )
        } else {
            // Viršutinė interaktyvi daugiaspalvė švytinti kapsulinė juosta
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                stats.categories.forEachIndexed { idx, cat ->
                    val weight = cat.sharePercent.toFloat().coerceAtLeast(1.8f)
                    val segColor = VIVID_CHART_PALETTE[idx % VIVID_CHART_PALETTE.size]
                    val isDimmed = highlightedName != null && highlightedName != cat.name
                    val segAlpha by animateFloatAsState(
                        targetValue = if (isDimmed) 0.25f else 0.96f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "basketSegAlpha_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(segColor.copy(alpha = segAlpha), segColor.copy(alpha = segAlpha * 0.78f))
                                )
                            )
                            .pressScaleClickable(pressedScale = 0.96f) {
                                highlightedName = if (highlightedName == cat.name) null else cat.name
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                stats.categories.forEachIndexed { idx, cat ->
                    val segColor = VIVID_CHART_PALETTE[idx % VIVID_CHART_PALETTE.size]
                    val isSelected = highlightedName == cat.name
                    val barFraction = ((cat.sharePercent.toFloat() / 100f).coerceIn(0.04f, 1f)) * revealProgress
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) segColor.copy(alpha = 0.14f) else Color.Transparent)
                            .pressScaleClickable(pressedScale = 0.98f) {
                                highlightedName = if (highlightedName == cat.name) null else cat.name
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(segColor)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) segColor else ForestColors.TextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoResizeAmountText(
                                text = "${cat.sharePercent.roundToInt()} %",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.wrapContentWidth()
                            )
                            cat.percentagePointDelta?.let { delta ->
                                val roundedDelta = delta.roundToInt()
                                val deltaColor = when {
                                    roundedDelta > 0 -> CASHFLOW_EXPENSE_ORANGE
                                    roundedDelta < 0 -> CASHFLOW_INCOME_EMERALD
                                    else -> ForestColors.TextSecondary
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = 78.dp)
                                        .clip(CircleShape)
                                        .background(deltaColor.copy(alpha = 0.16f))
                                        .border(0.8.dp, deltaColor.copy(alpha = 0.42f), CircleShape)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    AutoResizeAmountText(
                                        text = "${if (roundedDelta > 0) "+" else ""}$roundedDelta p. p.",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = deltaColor,
                                        minFontSize = 9.5.sp,
                                        modifier = Modifier.wrapContentWidth()
                                    )
                                }
                            }
                        }

                        // Švytinti tos pačios spalvos kapsulinė juosta
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                        ) {
                            val h = 4.5.dp.toPx()
                            val y = (size.height - h) / 2f
                            val r = CornerRadius(h / 2f, h / 2f)
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.07f),
                                topLeft = Offset(0f, y),
                                size = Size(size.width, h),
                                cornerRadius = r
                            )
                            val w = (size.width * barFraction).coerceAtLeast(h)
                            drawRoundRect(
                                color = segColor.copy(alpha = 0.30f),
                                topLeft = Offset(0f, 0f),
                                size = Size(w, size.height),
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                            )
                            drawRoundRect(
                                color = segColor,
                                topLeft = Offset(0f, y),
                                size = Size(w, h),
                                cornerRadius = r
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------- 3 SKILTIS (PARDUOTUVĖS): Segmentuotas ryškių spalvų žiedas su išorinėmis % žymomis ----------

@Composable
private fun StoreSpendingCard(
    stats: StoreSpendingStats,
    totalRealDiscounts: Double,
    revealProgress: Float,
    onStoreClick: (StoreSummary) -> Unit
) {
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val gold = ForestColors.ChampagneGold
    var focusedIndex by remember(stats.stores) { mutableStateOf<Int?>(null) }
    val focusedStore = focusedIndex?.takeIf { it in stats.stores.indices }?.let { stats.stores[it] }
    val density = LocalDensity.current

    GlassCard(
        cornerRadius = 22.dp,
        goldAccentBorder = true,
        contentPadding = PaddingValues(14.dp)
    ) {
        Text(
            text = strings.cardStoresTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ForestColors.TextPrimary
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (stats.stores.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Storefront,
                    contentDescription = null,
                    tint = ForestColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Šiuo laikotarpiu apsipirkimų nėra.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ForestColors.TextSecondary
                )
            }
        } else {
            val segments = remember(stats.stores) {
                var cursor = -90f
                stats.stores.mapIndexed { idx, store ->
                    val sweep = (store.shareOfTotal * 360f).coerceAtLeast(4f)
                    val start = cursor
                    cursor += sweep
                    Triple(idx, start, sweep)
                }
            }

            val labelPaint = remember(density) {
                Paint().apply {
                    isAntiAlias = true
                    textAlign = Paint.Align.CENTER
                    textSize = with(density) { 11.sp.toPx() }
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.size(270.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(segments) {
                                detectTapGestures { offset ->
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val dx = offset.x - cx
                                    val dy = offset.y - cy
                                    val dist = hypot(dx, dy)
                                    val innerR = size.width * 0.21f
                                    val outerR = size.width * 0.44f
                                    if (dist in innerR..outerR) {
                                        var deg = (atan2(dy, dx) * 180.0 / PI).toFloat()
                                        if (deg < -90f) deg += 360f
                                        val hit = segments.firstOrNull { (_, start, sweep) ->
                                            deg >= start && deg <= start + sweep
                                        }
                                        if (hit != null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            focusedIndex = if (focusedIndex == hit.first) null else hit.first
                                        }
                                    } else if (dist < innerR && focusedIndex != null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        focusedIndex = null
                                    }
                                }
                            }
                    ) {
                        val baseStroke = 21.dp.toPx()
                        val expandedStroke = 27.dp.toPx()
                        val glowStroke = 34.dp.toPx()
                        val pad = 42.dp.toPx() // Vieta išorinėms % žymoms aplink žiedą
                        val diameter = (size.minDimension - pad * 2f).coerceAtLeast(100.dp.toPx())
                        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                        val arcSize = Size(diameter, diameter)
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val ringRadius = diameter / 2f

                        // Vidinis šampaninio aukso stiklinis lankelis
                        drawCircle(
                            color = gold.copy(alpha = 0.26f),
                            radius = ringRadius - baseStroke / 2f - 5.dp.toPx(),
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // Fono žiedas
                        drawArc(
                            color = Color.White.copy(alpha = 0.06f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = baseStroke)
                        )

                        val gapDeg = 2.5f
                        segments.forEach { (idx, startAngle, sweep) ->
                            val segColor = VIVID_CHART_PALETTE[idx % VIVID_CHART_PALETTE.size]
                            val isSelected = focusedIndex == idx
                            val isDimmed = focusedIndex != null && !isSelected
                            val animatedSweep = ((sweep - gapDeg).coerceAtLeast(1.5f)) * revealProgress
                            val strokeW = if (isSelected) expandedStroke else baseStroke
                            val alpha = if (isDimmed) 0.25f else 0.96f

                            if (!isDimmed && animatedSweep > 1f) {
                                drawArc(
                                    color = segColor.copy(alpha = if (isSelected) 0.38f else 0.22f),
                                    startAngle = startAngle + gapDeg / 2f,
                                    sweepAngle = animatedSweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = if (isSelected) glowStroke + 4.dp.toPx() else glowStroke, cap = StrokeCap.Round)
                                )
                            }
                            if (animatedSweep > 0.5f) {
                                drawArc(
                                    color = segColor.copy(alpha = alpha),
                                    startAngle = startAngle + gapDeg / 2f,
                                    sweepAngle = animatedSweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                )
                            }

                            // Išorinė % žyma prie didesnių segmentų (>= 6 %) arba pasirinkto segmento
                            val pctInt = (stats.stores[idx].shareOfTotal * 100f).roundToInt()
                            if (revealProgress > 0.65f && (pctInt >= 6 || isSelected)) {
                                val midAngleRad = Math.toRadians((startAngle + sweep / 2f).toDouble())
                                val labelRadius = ringRadius + baseStroke / 2f + 16.dp.toPx()
                                val lx = cx + (cos(midAngleRad) * labelRadius).toFloat()
                                val ly = cy + (sin(midAngleRad) * labelRadius).toFloat()
                                labelPaint.color = if (isDimmed) {
                                    segColor.copy(alpha = 0.45f).toArgb()
                                } else {
                                    segColor.toArgb()
                                }
                                drawContext.canvas.nativeCanvas.drawText(
                                    "$pctInt %",
                                    lx,
                                    ly + labelPaint.textSize * 0.35f,
                                    labelPaint
                                )
                            }
                        }
                    }

                    // Centrinė suma (arba pasirinktos parduotuvės duomenys) – griežtai riboto 132.dp pločio
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(132.dp)
                            .clip(CircleShape)
                            .clickable(enabled = focusedStore != null) {
                                focusedStore?.let(onStoreClick)
                            }
                    ) {
                        if (focusedStore != null) {
                            val focusedColor = VIVID_CHART_PALETTE[(focusedIndex ?: 0) % VIVID_CHART_PALETTE.size]
                            Text(
                                text = focusedStore.storeName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = focusedColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            AutoResizeAmountText(
                                text = Formatters.formatEur(focusedStore.totalAmount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                minFontSize = 11.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                            AutoResizeAmountText(
                                text = "${(focusedStore.shareOfTotal * 100f).roundToInt()} % · ${formatKartai(focusedStore.tripCount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ForestColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                minFontSize = 9.5.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            AutoResizeAmountText(
                                text = Formatters.formatEur(stats.totalAmount),
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxFontSize = 19.sp,
                                minFontSize = 11.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                            AutoResizeAmountText(
                                text = formatApsipirkimai(stats.totalTrips),
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                minFontSize = 9.5.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Pilnas parduotuvių sąrašas su tiksliai segmentus atitinkančiais ryškiais taškais
            stats.stores.forEachIndexed { idx, store ->
                val storeColor = VIVID_CHART_PALETTE[idx % VIVID_CHART_PALETTE.size]
                val isSelected = focusedIndex == idx
                if (idx > 0) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) storeColor.copy(alpha = 0.14f) else Color.Transparent)
                        .pressScaleClickable(pressedScale = 0.98f) {
                            focusedIndex = idx
                            onStoreClick(store)
                        }
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(storeColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StoreLogoAvatar(
                        storeName = store.storeName,
                        size = 36.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = store.storeName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = ForestColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        AutoResizeAmountText(
                            text = "${formatKartai(store.tripCount)} · vid. ${Formatters.formatEur(store.averageReceipt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextSecondary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.widthIn(max = 112.dp)
                    ) {
                        AutoResizeAmountText(
                            text = Formatters.formatEur(store.totalAmount),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.End,
                            modifier = Modifier.wrapContentWidth(Alignment.End)
                        )
                        AutoResizeAmountText(
                            text = "${(store.shareOfTotal * 100f).roundToInt()} %",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = storeColor,
                            textAlign = TextAlign.End,
                            modifier = Modifier.wrapContentWidth(Alignment.End)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = strings.cardStoresHint,
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.TextSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(if (ForestColors.IsDark) Color(0xFF0A1712) else gold.copy(alpha = 0.12f))
                    .border(1.dp, gold.copy(alpha = 0.44f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Šį mėnesį pritaikyta nuolaidų:",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = ForestColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                AutoResizeAmountText(
                    text = Formatters.formatEur(totalRealDiscounts),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = gold,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .widthIn(max = 112.dp)
                        .wrapContentWidth(Alignment.End)
                )
            }
        }
    }
}

// ---------- 4 SKILTIS (LOJALUMAS): Nuolaidos ir lojalumo pinigai (100 % detalių išsaugota) ----------

@Composable
private fun DiscountsLoyaltyCard(
    stats: DiscountsLoyaltyStats,
    revealProgress: Float
) {
    val strings = LocalAppStrings.current
    val gold = ForestColors.ChampagneGold
    val mint = ForestColors.Mint

    val maxStoreBenefit = remember(stats.byStore) {
        stats.byStore.maxOfOrNull { it.discountSaved + it.loyaltyUsed + it.loyaltyEarned }
            ?.coerceAtLeast(1.0) ?: 1.0
    }

    GlassCard(
        cornerRadius = 22.dp,
        glowBorder = true,
        goldAccentBorder = true,
        contentPadding = PaddingValues(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.36f)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(listOf(GOLD_LIGHT, gold, Color.Transparent))
                )
        )
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = strings.cardDiscountsTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ForestColors.TextPrimary
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Ryškus šampaninio aukso bendras sutaupytas skaičius ant šalto tamsaus stiklo fono
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (ForestColors.IsDark) Color(0xFF0A1712) else gold.copy(alpha = 0.10f))
                .border(1.dp, gold.copy(alpha = 0.40f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = strings.savedDiscounts,
                style = MaterialTheme.typography.labelMedium,
                color = ForestColors.TextSecondary
            )
            AutoResizeAmountText(
                text = Formatters.formatEur(stats.totalDiscountSaved),
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
                fontWeight = FontWeight.ExtraBold,
                color = gold,
                maxFontSize = 24.sp,
                minFontSize = 14.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SummaryAmountRow(
                label = strings.loyaltyUsed,
                value = Formatters.formatEur(stats.totalLoyaltyUsed),
                valueColor = CASHFLOW_EXPENSE_ORANGE
            )
            SummaryAmountRow(
                label = strings.loyaltyEarned,
                value = "+${Formatters.formatEur(stats.totalLoyaltyEarned)}",
                valueColor = mint
            )
        }

        if (stats.byStore.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.09f))
            Spacer(modifier = Modifier.height(10.dp))

            stats.byStore.forEachIndexed { idx, store ->
                if (idx > 0) {
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
                val storeTotal = store.discountSaved + store.loyaltyUsed + store.loyaltyEarned
                val storeRatio = ((storeTotal / maxStoreBenefit).toFloat().coerceIn(0.06f, 1f)) * revealProgress
                val storeAccent = VIVID_CHART_PALETTE[idx % VIVID_CHART_PALETTE.size]

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(storeAccent)
                            )
                            Text(
                                text = store.storeName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ForestColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        AutoResizeAmountText(
                            text = Formatters.formatEur(storeTotal),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = gold,
                            modifier = Modifier.wrapContentWidth()
                        )
                    }

                    // Spalvota švytinti proporcijos juostelė po kiekviena parduotuve
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                    ) {
                        val h = 4.5.dp.toPx()
                        val y = (size.height - h) / 2f
                        val r = CornerRadius(h / 2f, h / 2f)
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.07f),
                            topLeft = Offset(0f, y),
                            size = Size(size.width, h),
                            cornerRadius = r
                        )
                        val w = (size.width * storeRatio).coerceAtLeast(h)
                        drawRoundRect(
                            color = storeAccent.copy(alpha = 0.30f),
                            topLeft = Offset(0f, 0f),
                            size = Size(w, size.height),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                        drawRoundRect(
                            brush = Brush.horizontalGradient(listOf(storeAccent, gold)),
                            topLeft = Offset(0f, y),
                            size = Size(w, h),
                            cornerRadius = r
                        )
                    }

                    if (store.discountSaved > 0.0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Sutaupyta nuolaidomis",
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoResizeAmountText(
                                text = Formatters.formatEur(store.discountSaved),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = gold,
                                modifier = Modifier.wrapContentWidth()
                            )
                        }
                    }
                    if (store.loyaltyUsed > 0.0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Panaudota lojalumo pinigų",
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoResizeAmountText(
                                text = Formatters.formatEur(store.loyaltyUsed),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = CASHFLOW_EXPENSE_ORANGE,
                                modifier = Modifier.wrapContentWidth()
                            )
                        }
                    }
                    if (store.loyaltyEarned > 0.0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Sukaupta už šį čekį",
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoResizeAmountText(
                                text = "+${Formatters.formatEur(store.loyaltyEarned)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = mint,
                                modifier = Modifier.wrapContentWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryAmountRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = ForestColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        AutoResizeAmountText(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            textAlign = TextAlign.End,
            modifier = Modifier
                .widthIn(max = 116.dp)
                .wrapContentWidth(Alignment.End)
        )
    }
}

private fun formatSignedPercent(value: Double): String {
    val sign = if (value > 0.0) "+" else ""
    return "$sign${formatOneDecimal(value)} %"
}

private fun formatSignedEurAmount(value: Double): String {
    val sign = if (value > 0.0) "+" else ""
    return "$sign${Formatters.formatEur(value)}"
}

private fun formatOneDecimal(value: Double): String {
    return String.format(Locale.forLanguageTag("lt-LT"), "%.1f", value)
}

private fun formatApsipirkimai(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..19 -> "$count apsipirkimų"
        mod10 == 1 -> "$count apsipirkimas"
        mod10 in 2..9 -> "$count apsipirkimai"
        else -> "$count apsipirkimų"
    }
}

private fun formatKartai(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..19 -> "$count kartų"
        mod10 == 1 -> "$count kartas"
        mod10 in 2..9 -> "$count kartai"
        else -> "$count kartų"
    }
}
