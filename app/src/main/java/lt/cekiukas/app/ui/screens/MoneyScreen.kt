package lt.cekiukas.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import lt.cekiukas.app.ui.components.CategoryIconCircle
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.components.GlassCard
import lt.cekiukas.app.ui.components.LocalParallaxTilt
import lt.cekiukas.app.ui.components.ScreenHeader
import lt.cekiukas.app.ui.components.pressScaleClickable
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/** Prabangi smaragdo, mėtos, turkio ir šampaninio aukso paletė „Analizė“ grafikams. */
private val LUXURY_EMERALD_GOLD_PALETTE = listOf(
    Color(0xFF10B981), // smaragdas
    Color(0xFF34D399), // mėtinis smaragdas
    Color(0xFF14B8A6), // turkis
    Color(0xFFE6C27A), // šampaninis auksas
    Color(0xFFC99A4E), // sodrus auksas
    Color(0xFF6EE7B7), // šviesi mėta
    Color(0xFF4B6B61)  // tamsus miško šiferis
)

private val EMERALD_BRIGHT = Color(0xFF34D399)
private val EMERALD_DEEP = Color(0xFF10B981)
private val GOLD_LIGHT = Color(0xFFF3D999)
private val GOLD_MAIN = Color(0xFFE6C27A)
private val GOLD_DEEP = Color(0xFF7A5F28)

/**
 * Ekranas „Statistika“ / „Analizė“ – futuristinis „Smaragdas + šampaninis auksas“ Liquid Glass dizainas.
 * Išsaugo 100 % visų esamų blokų, tekstų, skaičiavimų ir paspaudimų logikos (be kalendoriaus heatmap).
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

    // Sklandi 700 ms grafikų atsiradimo animacija perjungus režimą ar laikotarpį
    val chartRevealAnim = remember(state.range, state.periodLabel) { Animatable(0f) }
    LaunchedEffect(state.range, state.periodLabel) {
        chartRevealAnim.snapTo(0f)
        chartRevealAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
        )
    }
    val revealProgress = chartRevealAnim.value

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 6.dp,
            bottom = 120.dp + navBarBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            ScreenHeader(title = strings.statsTitle)
        }

        // Stiklinė „Mėnuo | Metai“ kapsulė su sklandžiai slenkančiu smaragdiniu indikatoriumi
        item(key = "range_filter") {
            RangeSegmentedPill(
                selected = state.range,
                onSelect = onRangeSelected,
                modifier = subtleParallaxMod
            )
        }

        // Kompaktiškas stiklinis datos perjungiklis < ... >
        item(key = "period_switcher") {
            GlassPeriodPillSwitcher(
                label = state.periodLabel,
                showArrows = state.range != StatsRange.ALL,
                onPrevious = onPreviousPeriod,
                onNext = onNextPeriod,
                onDateClick = { showPeriodDatePicker = true }
            )
        }

        // A) Metų išlaidos (rodoma „Metai“ režime)
        if (state.range == StatsRange.YEAR && state.yearlyBars.isNotEmpty()) {
            item(key = "card_yearly_chart") {
                YearlyBarChartCard(
                    bars = state.yearlyBars,
                    revealProgress = revealProgress,
                    modifier = subtleParallaxMod
                )
            }
        }

        // B) Mano infliacija (tamsus stiklas su švytinčiu puslankiu ir šampaninio aukso akcentu)
        item(key = "card_inflation") {
            InflationCard(
                stats = state.inflation,
                revealProgress = revealProgress,
                onOpenBasket = { showInflationBasket = true },
                modifier = subtleParallaxMod
            )
        }

        // C) Išleista per mėnesį / metus
        item(key = "card_spending") {
            MonthlySpendingCard(
                range = state.range,
                stats = state.spending,
                revealProgress = revealProgress
            )
        }

        // D) Išlaidos pagal kategorijas su palyginimu (MoM %) ir švytinčiomis proporcijų juostelėmis
        if (state.categorySpendingMoM.isNotEmpty()) {
            item(key = "card_category_mom") {
                CategoryMoMCard(
                    rows = state.categorySpendingMoM,
                    showComparison = state.range != StatsRange.ALL,
                    revealProgress = revealProgress
                )
            }
        }

        // E) Krepšelio sudėtis (rodoma tik jei įjungta nustatymuose)
        if (state.showBasketComposition) {
            item(key = "card_basket") {
                BasketCompositionCard(
                    stats = state.basket,
                    revealProgress = revealProgress
                )
            }
        }

        // F) Išlaidos pagal parduotuves (smaragdo/turkio/aukso žiedas + pilnas sąrašas + nuolaidos)
        item(key = "card_stores") {
            StoreSpendingCard(
                stats = state.stores,
                totalRealDiscounts = state.discountsLoyalty.totalDiscountSaved + state.discountsLoyalty.totalLoyaltyUsed,
                revealProgress = revealProgress,
                onStoreClick = { store -> storeDialogTarget = store }
            )
        }

        // G) Pajamos ir išlaidos per 6 mėnesius (permatomos kapsulinės kolonos + auksinė balanso kreivė)
        item(key = "card_cashflow") {
            SixMonthCashflowCard(
                stats = state.cashflow6m,
                revealProgress = revealProgress
            )
        }

        // H) Nuolaidos ir lojalumo pinigai (visa detali informacija + parduotuvių proporcijos)
        item(key = "card_discounts") {
            DiscountsLoyaltyCard(
                stats = state.discountsLoyalty,
                revealProgress = revealProgress
            )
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
                            Text(
                                text = Formatters.formatEur(entry.receipt.totalAmount),
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = ForestColors.TextPrimary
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
            .height(46.dp)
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
            .padding(4.dp)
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

        // Sklandžiai slenkantis švytintis smaragdinis indikatorius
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
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showArrows) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .pressScaleClickable(pressedScale = 0.88f, onClick = onPrevious),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Ankstesnis laikotarpis",
                        tint = gold,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .pressScaleClickable(pressedScale = 0.95f, onClick = onDateClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Pasirinkti datą kalendoriuje",
                    tint = ForestColors.Mint,
                    modifier = Modifier.size(15.dp)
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
                        .size(30.dp)
                        .clip(CircleShape)
                        .pressScaleClickable(pressedScale = 0.88f, onClick = onNext),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Kitas laikotarpis",
                        tint = gold,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

private const val FILTER_ALL_CATEGORIES = "Visos"
private const val FILTER_HEATING_FUEL = "Šildymas / Kuras"

// ---------- A) Metų išlaidos (rodoma „Metai“ režime) ----------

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

    val totalSum = barValues.sum()
    val nonZeroMonths = barValues.count { it > 0.0 }.coerceAtLeast(1)
    val avgMonthly = totalSum / nonZeroMonths
    val maxVal = (barValues.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val safeSelectedIdx = selectedBarIndex.coerceIn(0, (bars.size - 1).coerceAtLeast(0))
    val gold = ForestColors.ChampagneGold
    val emerald = ForestColors.Emerald
    val mint = ForestColors.Mint

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        goldAccentBorder = true,
        contentPadding = PaddingValues(18.dp)
    ) {
        Text(
            text = "Metų išlaidos (${bars.size} mėn.)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ForestColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Vid. per mėn.: ${Formatters.formatEur(avgMonthly)} · Iš viso: ${Formatters.formatEur(totalSum)}",
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = ForestColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Stiklinės filtrų kapsulės (aktyvi švyti smaragdu)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            availableCategories.forEach { cat ->
                val active = selectedCategory == cat
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (active) {
                                Brush.horizontalGradient(listOf(Color(0xFF2ED188), Color(0xFF059669)))
                            } else {
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF0B1C14).copy(alpha = 0.65f),
                                        Color(0xFF0B1C14).copy(alpha = 0.65f)
                                    )
                                )
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (active) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f),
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

        // Pasirinkto mėnesio suma
        if (bars.isNotEmpty()) {
            val chosenBar = bars[safeSelectedIdx]
            val chosenAmt = barValues[safeSelectedIdx]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF07140E).copy(alpha = 0.62f))
                    .border(1.dp, emerald.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = chosenBar.fullLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ForestColors.TextPrimary
                )
                Text(
                    text = Formatters.formatEur(chosenAmt),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = mint
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Permatomi švytintys smaragdiniai stulpeliai su ryškia viršutine briauna ir glow aplink pasirinktą mėnesį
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
                        color = gold.copy(alpha = 0.72f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.4.dp.toPx(),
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

                            // Švelnus švytėjimas aplink pasirinktą mėnesį
                            if (isSelected && amount > 0.0) {
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            mint.copy(alpha = 0.35f),
                                            emerald.copy(alpha = 0.14f),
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

                            // Permatomas švytintis smaragdinis stulpelis
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = when {
                                        isSelected -> listOf(
                                            Color(0xFF6EE7B7).copy(alpha = 0.95f),
                                            emerald.copy(alpha = 0.72f),
                                            Color(0xFF064E3B).copy(alpha = 0.34f)
                                        )
                                        amount > 0.0 -> listOf(
                                            mint.copy(alpha = 0.62f),
                                            emerald.copy(alpha = 0.36f),
                                            Color(0xFF064E3B).copy(alpha = 0.18f)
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

                            // Ryški švytinti viršutinė stulpelio briauna
                            if (amount > 0.0) {
                                drawLine(
                                    color = if (isSelected) Color(0xFFFFF6DE) else Color(0xFFA7F3D0).copy(alpha = 0.80f),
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
                    color = if (isSelected) mint else ForestColors.TextSecondary,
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

// ---------- B) Mano infliacija (švytintis puslankio lankas + 5 mini stikliniai brūkšneliai) ----------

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
        contentPadding = PaddingValues(18.dp)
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

        Spacer(modifier = Modifier.height(14.dp))

        // Kairė: švytintis puslankio lankas (smaragdas -> šampaninis auksas) | Dešinė: pilna esama informacija
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Švytintis puslankio indikatorius (Canvas)
            Box(
                modifier = Modifier.size(width = 128.dp, height = 112.dp),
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

                    // Stiklinis foninis lankas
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
                        // Švytėjimo sluoksnis (glow)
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
                        // Ryškus gradientinis lankas (#34D399 -> #E6C27A)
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
                    modifier = Modifier.padding(top = 14.dp)
                ) {
                    Text(
                        text = gaugeCenterText,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = if (gaugeCenterText.length > 7) 18.sp else 22.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = gold,
                        maxLines = 1
                    )
                    Text(
                        text = "Krepšelio pokytis",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = ForestColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }

            // Dešinė: pilna esama informacija ir 5 mini stikliniai progreso brūkšneliai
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
                        Text(
                            text = "Oficiali metinė infliacija: $officialText %",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.TextPrimary
                        )
                        if (stats.monthlyExpenseBase > 0.0) {
                            Text(
                                text = "Teorinis poveikis: ${formatSignedEurAmount(theoMonthly)}/mėn. (${formatSignedEurAmount(theoYearly)}/metus)",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium,
                                color = gold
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
                    Text(
                        text = "Poveikis: ${formatSignedEurAmount(monthly)}/mėn.",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = impactColor
                    )
                    Text(
                        text = "(${formatSignedEurAmount(yearly)}/metus)",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = ForestColors.TextSecondary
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
                        Text(
                            text = compText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = compColor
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

                // Krepšelis: X/5 prekių su 5 mini stikliniais progreso brūkšneliais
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

        // Pilno pločio stiklinė kapsulė su auksiniu akcentu „Įvesti / tvarkyti krepšelį“
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(gold.copy(alpha = 0.16f), emerald.copy(alpha = 0.12f))
                    )
                )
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

// ---------- C) Išleista per mėnesį / metus ----------

@Composable
private fun MonthlySpendingCard(
    range: StatsRange,
    stats: MonthlySpendingStats,
    revealProgress: Float
) {
    val strings = LocalAppStrings.current
    val gold = ForestColors.ChampagneGold
    val mint = ForestColors.Mint
    val emerald = ForestColors.Emerald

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
        contentPadding = PaddingValues(18.dp)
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = Formatters.formatEur(stats.currentTotal),
                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            stats.percentChange?.let { pct ->
                val isIncrease = pct > 0.0
                val pillColor = if (isIncrease) gold else mint
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillColor.copy(alpha = 0.16f))
                        .border(1.dp, pillColor.copy(alpha = 0.45f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${if (pct > 0) "+" else ""}${pct.roundToInt()} %",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = pillColor
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (range != StatsRange.ALL) {
            Text(
                text = "${strings.prevPeriodLabel}: ${Formatters.formatEur(stats.previousTotal)}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = ForestColors.TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Plona švytinti horizontali smaragdo–aukso progreso juostelė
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
                brush = Brush.horizontalGradient(listOf(mint.copy(alpha = 0.35f), gold.copy(alpha = 0.35f))),
                topLeft = Offset(0f, 0f),
                size = Size(fillW, size.height),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(emerald, mint, gold)),
                topLeft = Offset(0f, y),
                size = Size(fillW, h),
                cornerRadius = r
            )
        }

        // Stiklinė smaragdinė kapsulė „Likutis: ... (sutaupyta ... %)“
        if (stats.incomeInPeriod > 0.0) {
            Spacer(modifier = Modifier.height(12.dp))
            val isPositive = stats.netBalance >= 0.0
            val balanceColor = if (isPositive) mint else ForestColors.Coral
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
                    .border(1.dp, balanceColor.copy(alpha = 0.42f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = balanceText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = balanceColor
                )
            }
        }
    }
}

// ---------- D) Išlaidos pagal kategorijas (vienas stiklinis blokas su švytinčiomis proporcijų juostelėmis) ----------

@Composable
private fun CategoryMoMCard(
    rows: List<CategoryMoMRow>,
    showComparison: Boolean,
    revealProgress: Float
) {
    val totalCatSum = remember(rows) { rows.sumOf { it.currentAmount }.coerceAtLeast(1.0) }
    val maxCatAmt = remember(rows) { (rows.maxOfOrNull { it.currentAmount } ?: 1.0).coerceAtLeast(1.0) }
    val gold = ForestColors.ChampagneGold
    val mint = ForestColors.Mint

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
                    modifier = Modifier.padding(vertical = 9.dp)
                )
            }
            val barFraction = ((row.currentAmount / maxCatAmt).toFloat().coerceIn(0.05f, 1f)) * revealProgress
            val sharePct = ((row.currentAmount / totalCatSum) * 100.0).roundToInt()
            val accentColor = LUXURY_EMERALD_GOLD_PALETTE[idx % LUXURY_EMERALD_GOLD_PALETTE.size]

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryIconCircle(
                        category = row.category,
                        size = 34.dp,
                        iconSize = 17.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = row.category,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = ForestColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = Formatters.formatEur(row.currentAmount),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = ForestColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$sharePct %",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = gold
                    )
                    if (showComparison && row.percentChange != null) {
                        val rounded = row.percentChange.roundToInt()
                        val (badgeText, badgeColor) = when {
                            rounded < 0 -> "↓ $rounded %" to mint
                            rounded > 0 -> "↑ +$rounded %" to ForestColors.Coral
                            else -> "0 %" to ForestColors.TextSecondary
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(badgeColor.copy(alpha = 0.16f))
                                .border(0.8.dp, badgeColor.copy(alpha = 0.35f), CircleShape)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = badgeColor
                            )
                        }
                    }
                }

                // Plona švytinti proporcijos juostelė
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                ) {
                    val h = 4.dp.toPx()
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
                        color = accentColor.copy(alpha = 0.28f),
                        topLeft = Offset(0f, 0f),
                        size = Size(w, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(accentColor, gold.copy(alpha = 0.85f))),
                        topLeft = Offset(0f, y),
                        size = Size(w, h),
                        cornerRadius = r
                    )
                }
            }
        }
    }
}

// ---------- E) Krepšelio sudėtis (švytinčios smaragdo / turkio / šampaninio aukso kapsulinės juostos) ----------

@Composable
private fun BasketCompositionCard(
    stats: BasketCompositionStats,
    revealProgress: Float
) {
    val strings = LocalAppStrings.current
    var highlightedName by remember(stats.categories) { mutableStateOf<String?>(null) }
    val gold = ForestColors.ChampagneGold
    val mint = ForestColors.Mint

    GlassCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp)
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
            // Viršutinė interaktyvi smaragdo / turkio / šampaninio aukso kapsulinė juosta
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
                    val segColor = LUXURY_EMERALD_GOLD_PALETTE[idx % LUXURY_EMERALD_GOLD_PALETTE.size]
                    val isDimmed = highlightedName != null && highlightedName != cat.name
                    val segAlpha by animateFloatAsState(
                        targetValue = if (isDimmed) 0.26f else 0.95f,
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
                                    listOf(segColor.copy(alpha = segAlpha), segColor.copy(alpha = segAlpha * 0.72f))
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
                    val segColor = LUXURY_EMERALD_GOLD_PALETTE[idx % LUXURY_EMERALD_GOLD_PALETTE.size]
                    val isSelected = highlightedName == cat.name
                    val barFraction = ((cat.sharePercent.toFloat() / 100f).coerceIn(0.04f, 1f)) * revealProgress
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) gold.copy(alpha = 0.10f) else Color.Transparent)
                            .pressScaleClickable(pressedScale = 0.98f) {
                                highlightedName = if (highlightedName == cat.name) null else cat.name
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(segColor)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) gold else ForestColors.TextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${cat.sharePercent.roundToInt()} %",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = ForestColors.TextPrimary
                            )
                            cat.percentagePointDelta?.let { delta ->
                                val roundedDelta = delta.roundToInt()
                                val deltaColor = when {
                                    roundedDelta > 0 -> gold
                                    roundedDelta < 0 -> mint
                                    else -> ForestColors.TextSecondary
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(deltaColor.copy(alpha = 0.14f))
                                        .border(0.8.dp, deltaColor.copy(alpha = 0.34f), CircleShape)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${if (roundedDelta > 0) "+" else ""}$roundedDelta p. p.",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold,
                                        color = deltaColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Plona švytinti smaragdo / turkio / aukso kapsulinė juosta
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(barFraction)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(segColor.copy(alpha = 0.95f), segColor.copy(alpha = 0.50f))
                                        )
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------- F) Išlaidos pagal parduotuves (prabangi smaragdo/turkio/aukso paletė + interaktyvus žiedas) ----------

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
    val emerald = ForestColors.Emerald
    var focusedIndex by remember(stats.stores) { mutableStateOf<Int?>(null) }
    val focusedStore = focusedIndex?.takeIf { it in stats.stores.indices }?.let { stats.stores[it] }

    GlassCard(
        cornerRadius = 22.dp,
        goldAccentBorder = true,
        contentPadding = PaddingValues(18.dp)
    ) {
        Text(
            text = strings.cardStoresTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ForestColors.TextPrimary
        )

        Spacer(modifier = Modifier.height(14.dp))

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
            // Interaktyvus žiedas su 2.8° tarpais, StrokeCap.Round ir švytėjimu (glow)
            val segments = remember(stats.stores) {
                var cursor = -90f
                stats.stores.mapIndexed { idx, store ->
                    val sweep = (store.shareOfTotal * 360f).coerceAtLeast(4f)
                    val start = cursor
                    cursor += sweep
                    Triple(idx, start, sweep)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.size(214.dp),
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
                                    val innerR = size.width * 0.25f
                                    val outerR = size.width * 0.50f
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
                        val baseStroke = 20.dp.toPx()
                        val expandedStroke = 26.dp.toPx()
                        val glowStroke = 32.dp.toPx()
                        val pad = 20.dp.toPx()
                        val diameter = size.minDimension - pad * 2f
                        val topLeft = Offset(pad, pad)
                        val arcSize = Size(diameter, diameter)

                        // Vidinis šampaninio aukso stiklinis lankelis
                        drawCircle(
                            brush = Brush.sweepGradient(
                                listOf(gold.copy(alpha = 0.32f), emerald.copy(alpha = 0.22f), gold.copy(alpha = 0.32f))
                            ),
                            radius = diameter / 2f - baseStroke / 2f - 5.dp.toPx(),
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

                        val gapDeg = 3.0f
                        segments.forEach { (idx, startAngle, sweep) ->
                            val segColor = LUXURY_EMERALD_GOLD_PALETTE[idx % LUXURY_EMERALD_GOLD_PALETTE.size]
                            val isSelected = focusedIndex == idx
                            val isDimmed = focusedIndex != null && !isSelected
                            val animatedSweep = ((sweep - gapDeg).coerceAtLeast(1.5f)) * revealProgress
                            val strokeW = if (isSelected) expandedStroke else baseStroke
                            val alpha = if (isDimmed) 0.26f else 0.94f

                            if (!isDimmed && animatedSweep > 1f) {
                                drawArc(
                                    color = segColor.copy(alpha = if (isSelected) 0.34f else 0.20f),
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
                        }
                    }

                    // Centrinė suma (arba pasirinktos parduotuvės suma)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .padding(horizontal = 28.dp)
                            .clip(CircleShape)
                            .clickable(enabled = focusedStore != null) {
                                focusedStore?.let(onStoreClick)
                            }
                    ) {
                        if (focusedStore != null) {
                            Text(
                                text = focusedStore.storeName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = gold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Formatters.formatEur(focusedStore.totalAmount),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "${(focusedStore.shareOfTotal * 100f).roundToInt()} % · ${formatKartai(focusedStore.tripCount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ForestColors.TextSecondary
                            )
                        } else {
                            Text(
                                text = Formatters.formatEur(stats.totalAmount),
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = formatApsipirkimai(stats.totalTrips),
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Pilnas parduotuvių sąrašas su prabangios paletės taškais, sumomis ir procentais
            stats.stores.forEachIndexed { idx, store ->
                val storeColor = LUXURY_EMERALD_GOLD_PALETTE[idx % LUXURY_EMERALD_GOLD_PALETTE.size]
                val isSelected = focusedIndex == idx
                if (idx > 0) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) gold.copy(alpha = 0.12f) else Color.Transparent)
                        .pressScaleClickable(pressedScale = 0.98f) {
                            focusedIndex = idx
                            onStoreClick(store)
                        }
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(storeColor)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = store.storeName,
                            style = MaterialTheme.typography.titleSmall,
                            color = ForestColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatKartai(store.tripCount)} · vid. ${Formatters.formatEur(store.averageReceipt)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = ForestColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Formatters.formatEur(store.totalAmount),
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.TextPrimary
                        )
                        Text(
                            text = "${(store.shareOfTotal * 100f).roundToInt()} %",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = gold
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
                    .background(gold.copy(alpha = 0.14f))
                    .border(1.dp, gold.copy(alpha = 0.40f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Šį mėnesį pritaikyta nuolaidų:",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = ForestColors.TextPrimary
                )
                Text(
                    text = Formatters.formatEur(totalRealDiscounts),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = gold
                )
            }
        }
    }
}

// ---------- G) Pajamos ir išlaidos per 6 mėnesius (smaragdinės + auksinės kolonos ir balanso kreivė) ----------

@Composable
private fun SixMonthCashflowCard(
    stats: SixMonthCashflowStats,
    revealProgress: Float
) {
    val strings = LocalAppStrings.current
    val axisColor = Color.White.copy(alpha = 0.12f)
    val mint = ForestColors.Mint
    val gold = ForestColors.ChampagneGold
    var selectedIdx by remember(stats.months.size) { mutableStateOf<Int?>(null) }

    GlassCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp)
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
                    .background(Color(0xFF07140E).copy(alpha = 0.68f))
                    .border(1.dp, gold.copy(alpha = 0.40f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = inspected.shortLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = gold
                )
                Text(
                    text = "+${Formatters.formatEur(inspected.income)}  ·  -${Formatters.formatEur(inspected.expenses)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = ForestColors.TextPrimary
                )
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
                    .height(158.dp)
            ) {
                val count = points.size
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.28f).coerceAtMost(18.dp.toPx())
                val gap = 4.dp.toPx()
                val bottomY = size.height - 2.dp.toPx()
                val maxBarH = size.height - 16.dp.toPx()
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
                    val alphaMul = if (isDimmed) 0.34f else 1f

                    // Pajamų kapsulinė kolona: smaragdinis gradientas (#34D399 -> #064E3B 0.25) su šviečiančiu kraštu
                    if (incH > 1f) {
                        val incLeft = centerX - gap / 2f - barWidth
                        val incTop = bottomY - incH
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    EMERALD_BRIGHT.copy(alpha = 0.92f * alphaMul),
                                    Color(0xFF064E3B).copy(alpha = 0.25f * alphaMul)
                                ),
                                startY = incTop,
                                endY = bottomY
                            ),
                            topLeft = Offset(incLeft, incTop),
                            size = Size(barWidth, incH),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            color = Color(0xFFA7F3D0).copy(alpha = 0.45f * alphaMul),
                            topLeft = Offset(incLeft, incTop),
                            size = Size(barWidth, incH),
                            cornerRadius = radius,
                            style = Stroke(width = 0.9.dp.toPx())
                        )
                    }

                    // Išlaidų kapsulinė kolona: šampaninio aukso gradientas (#F3D999 -> #7A5F28 0.25) su šviečiančiu kraštu
                    if (expH > 1f) {
                        val expLeft = centerX + gap / 2f
                        val expTop = bottomY - expH
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    GOLD_LIGHT.copy(alpha = 0.92f * alphaMul),
                                    GOLD_DEEP.copy(alpha = 0.25f * alphaMul)
                                ),
                                startY = expTop,
                                endY = bottomY
                            ),
                            topLeft = Offset(expLeft, expTop),
                            size = Size(barWidth, expH),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            color = Color(0xFFFFF6DE).copy(alpha = 0.45f * alphaMul),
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

                // Glotni švytinti auksinė/smaragdinė balanso kreivė su šviečiančiais mazgų taškais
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
                        brush = Brush.horizontalGradient(listOf(mint.copy(alpha = 0.30f), gold.copy(alpha = 0.34f))),
                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = bezier,
                        brush = Brush.horizontalGradient(listOf(mint, GOLD_LIGHT, gold)),
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    trendCoords.forEachIndexed { idx, pt ->
                        val active = selectedIdx == idx
                        drawCircle(
                            color = gold.copy(alpha = if (active) 0.50f else 0.28f),
                            radius = if (active) 7.5.dp.toPx() else 5.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = Color(0xFFFFF8E5),
                            radius = if (active) 3.dp.toPx() else 2.2.dp.toPx(),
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
                        isSelected -> gold
                        netInt > 0 -> mint
                        netInt < 0 -> ForestColors.Coral
                        else -> ForestColors.TextSecondary
                    }
                    val netLabel = when {
                        netInt > 0 -> "+$netInt"
                        netInt < 0 -> "$netInt"
                        else -> "0"
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) gold.copy(alpha = 0.14f) else Color.Transparent)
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
                            color = if (isSelected) gold else ForestColors.TextSecondary,
                            maxLines = 1
                        )
                        Text(
                            text = netLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = netColor,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LegendSquare(color = EMERALD_BRIGHT, label = strings.legendIncome)
                LegendSquare(color = GOLD_MAIN, label = strings.legendExpense)
                Text(
                    text = strings.legendNetBottom,
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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

// ---------- H) Nuolaidos ir lojalumo pinigai (išsaugota visa detali informacija + parduotuvių proporcijos) ----------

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
        contentPadding = PaddingValues(18.dp)
    ) {
        // Subtilus švytintis šampaninio aukso akcento brūkšnelis viršuje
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

        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SummaryAmountRow(
                label = strings.savedDiscounts,
                value = Formatters.formatEur(stats.totalDiscountSaved),
                valueColor = gold
            )
            SummaryAmountRow(
                label = strings.loyaltyUsed,
                value = Formatters.formatEur(stats.totalLoyaltyUsed),
                valueColor = gold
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

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = store.storeName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ForestColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = Formatters.formatEur(storeTotal),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = gold
                        )
                    }

                    // Plona auksinė proporcijos juostelė po parduotuvės pavadinimu
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.07f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(storeRatio)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(listOf(GOLD_LIGHT, gold, GOLD_DEEP.copy(alpha = 0.5f)))
                                )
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
                                color = ForestColors.TextSecondary
                            )
                            Text(
                                text = Formatters.formatEur(store.discountSaved),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = gold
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
                                color = ForestColors.TextSecondary
                            )
                            Text(
                                text = Formatters.formatEur(store.loyaltyUsed),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = gold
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
                                color = ForestColors.TextSecondary
                            )
                            Text(
                                text = "+${Formatters.formatEur(store.loyaltyEarned)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = mint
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
            color = ForestColors.TextPrimary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = valueColor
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
