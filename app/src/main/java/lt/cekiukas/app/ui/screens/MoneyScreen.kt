package lt.cekiukas.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import lt.cekiukas.app.ui.YearlyMonthBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import lt.cekiukas.app.ui.components.CategoryIconCircle
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.components.GlassCard
import lt.cekiukas.app.ui.components.PeriodSwitcher
import lt.cekiukas.app.ui.components.ScreenHeader
import lt.cekiukas.app.ui.components.pressScaleClickable
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/** Ekranas „Kur pinigai“ (antraštė „Statistika“) – 4 segmentų filtras ir 6 kortelės 1:1 pagal dizainą. */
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
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            ScreenHeader(title = strings.statsTitle)
        }

        // 4 segmentų piliulės filtras
        item(key = "range_filter") {
            RangeSegmentedPill(
                selected = state.range,
                onSelect = onRangeSelected
            )
        }

        // Laikotarpio perjungiklis (paspaudus ant datos teksto atsidaro kalendorius)
        item(key = "period_switcher") {
            if (state.range == StatsRange.ALL) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showPeriodDatePicker = true }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Pasirinkti datą kalendoriuje",
                        tint = ForestColors.Mint,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = state.periodLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = ForestColors.TextSecondary
                    )
                }
            } else {
                PeriodSwitcher(
                    label = state.periodLabel,
                    onPrevious = onPreviousPeriod,
                    onNext = onNextPeriod,
                    onDateClick = { showPeriodDatePicker = true }
                )
            }
        }

        // 1) Jei pasirinkta „Metai“ – rodome 6–12 mėn. interaktyvią stulpelinę diagramą su kategorijų filtru
        if (state.range == StatsRange.YEAR && state.yearlyBars.isNotEmpty()) {
            item(key = "card_yearly_chart") {
                YearlyBarChartCard(bars = state.yearlyBars)
            }
        }

        // 1b) Mano infliacija
        item(key = "card_inflation") {
            InflationCard(
                stats = state.inflation,
                onOpenBasket = { showInflationBasket = true }
            )
        }

        // 2) Išleista per mėnesį
        item(key = "card_spending") {
            MonthlySpendingCard(
                range = state.range,
                stats = state.spending
            )
        }

        // 2b) Išlaidos pagal kategorijas su palyginimu (MoM %)
        if (state.categorySpendingMoM.isNotEmpty()) {
            item(key = "card_category_mom") {
                CategoryMoMCard(
                    rows = state.categorySpendingMoM,
                    showComparison = state.range != StatsRange.ALL
                )
            }
        }

        // 3) Krepšelio sudėtis (rodoma tik jei įjungta nustatymuose)
        if (state.showBasketComposition) {
            item(key = "card_basket") {
                BasketCompositionCard(stats = state.basket)
            }
        }

        // 4) Išlaidos pagal parduotuves + realios nuolaidos
        item(key = "card_stores") {
            StoreSpendingCard(
                stats = state.stores,
                totalRealDiscounts = state.discountsLoyalty.totalDiscountSaved + state.discountsLoyalty.totalLoyaltyUsed,
                onStoreClick = { store -> storeDialogTarget = store }
            )
        }

        // 5) Pajamos ir išlaidos per 6 mėnesius
        item(key = "card_cashflow") {
            SixMonthCashflowCard(stats = state.cashflow6m)
        }

        // 6) Nuolaidos ir lojalumo pinigai
        item(key = "card_discounts") {
            DiscountsLoyaltyCard(stats = state.discountsLoyalty)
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
            title = { Text("${store.storeName} (${formatKartai(store.tripCount)})") },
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
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ForestColors.TextPrimary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = ForestColors.TextSecondary
                            )
                        }
                        HorizontalDivider(color = ForestColors.CardBorder)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { storeDialogTarget = null }) {
                    Text(strings.close)
                }
            }
        )
    }
}

// ---------- Perjungiklis „Mėnuo / Metai“ ----------

@Composable
private fun RangeSegmentedPill(
    selected: StatsRange,
    onSelect: (StatsRange) -> Unit
) {
    val strings = LocalAppStrings.current
    val emerald = ForestColors.Emerald
    val gold = ForestColors.ChampagneGold
    val isDark = ForestColors.IsDark
    val pillShape = RoundedCornerShape(24.dp)
    val options = listOf(
        StatsRange.MONTH to strings.rangeMonth,
        StatsRange.YEAR to strings.rangeYear
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(pillShape)
            .background(
                if (isDark) Color(0xFF0E2018).copy(alpha = 0.72f) else Color(0xEEFFFFFF)
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        gold.copy(alpha = 0.42f),
                        emerald.copy(alpha = 0.25f),
                        Color.White.copy(alpha = 0.06f)
                    )
                ),
                shape = pillShape
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (range, rangeLabel) ->
            val isActive = selected == range ||
                (range == StatsRange.MONTH && selected != StatsRange.YEAR)
            val textColor by animateColorAsState(
                targetValue = if (isActive) Color.White else ForestColors.TextSecondary,
                label = "rangePillText"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .then(
                        if (isActive) {
                            Modifier
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF10B981), Color(0xFF059669))
                                    )
                                )
                                .border(
                                    1.dp,
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFFFFF3D6).copy(alpha = 0.55f),
                                            emerald.copy(alpha = 0.35f)
                                        )
                                    ),
                                    RoundedCornerShape(20.dp)
                                )
                        } else {
                            Modifier
                        }
                    )
                    .pressScaleClickable(pressedScale = 0.96f) { onSelect(range) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = rangeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
}

private const val FILTER_ALL_CATEGORIES = "Visos"
private const val FILTER_HEATING_FUEL = "Šildymas / Kuras"

// ---------- Metų (6–12 mėn.) interaktyvi stulpelinė diagrama ----------

@Composable
private fun YearlyBarChartCard(
    bars: List<YearlyMonthBar>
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
        cornerRadius = 20.dp,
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
            style = MaterialTheme.typography.bodySmall,
            color = ForestColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Kategorijų filtras su haptic paspaudimu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            availableCategories.forEach { cat ->
                val active = selectedCategory == cat
                val shape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(
                            if (active) {
                                Brush.horizontalGradient(listOf(gold.copy(alpha = 0.28f), emerald.copy(alpha = 0.28f)))
                            } else {
                                Brush.horizontalGradient(listOf(Color(0xFF0A1711).copy(alpha = 0.65f), Color(0xFF0A1711).copy(alpha = 0.65f)))
                            }
                        )
                        .border(
                            1.dp,
                            if (active) gold.copy(alpha = 0.72f) else ForestColors.CardBorder,
                            shape
                        )
                        .pressScaleClickable(pressedScale = 0.94f) { selectedCategory = cat }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = cat,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) gold else ForestColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Pasirinkto stulpelio tiksli suma stikliniame kaspine
        if (bars.isNotEmpty()) {
            val chosenBar = bars[safeSelectedIdx]
            val chosenAmt = barValues[safeSelectedIdx]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF091610).copy(alpha = 0.65f))
                    .border(1.dp, gold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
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
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = gold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Futuristinė švytinti stulpelinė diagrama (smaragdo + šampaninio aukso stulpeliai)
        val chartHeight = 152.dp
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
                    val targetFraction = (amount / maxVal).toFloat().coerceIn(0f, 1f)
                    val animFraction by animateFloatAsState(
                        targetValue = targetFraction.coerceAtLeast(if (amount > 0.0) 0.07f else 0.02f),
                        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
                        label = "yearBar$idx"
                    )
                    val isSelected = idx == safeSelectedIdx
                    val barShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 2.dp, bottomEnd = 2.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(barShape)
                            .pressScaleClickable(pressedScale = 0.95f) { selectedBarIndex = idx },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.78f)
                                .fillMaxHeight(animFraction)
                                .clip(barShape)
                                .background(
                                    when {
                                        isSelected -> Brush.verticalGradient(
                                            colors = listOf(Color(0xFFFFF0C8), gold, gold.copy(alpha = 0.35f))
                                        )
                                        amount > 0.0 -> Brush.verticalGradient(
                                            colors = listOf(mint.copy(alpha = 0.72f), emerald.copy(alpha = 0.24f))
                                        )
                                        else -> Brush.verticalGradient(
                                            colors = listOf(ForestColors.CardBorder.copy(alpha = 0.4f), Color.Transparent)
                                        )
                                    }
                                )
                                .border(
                                    width = if (isSelected) 1.dp else 0.6.dp,
                                    color = if (isSelected) Color(0xFFFFF5DB).copy(alpha = 0.8f) else mint.copy(alpha = 0.28f),
                                    shape = barShape
                                )
                        )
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
                    color = if (isSelected) gold else ForestColors.TextSecondary,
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

// ---------- 1) Mano infliacija ----------

@Composable
private fun InflationCard(
    stats: InflationStats,
    onOpenBasket: () -> Unit
) {
    val strings = LocalAppStrings.current
    val gold = ForestColors.ChampagneGold
    val emerald = ForestColors.Emerald
    GlassCard(
        onClick = onOpenBasket,
        cornerRadius = 20.dp,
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
                color = ForestColors.TextPrimary
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Atidaryti infliacijos krepšelį",
                tint = ForestColors.TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (!stats.hasDisplayableInflation) {
            val official = stats.officialInflationPercent
            if (official != null) {
                val officialText = Formatters.formatCleanPercentLt(official)
                val theoMonthly = stats.officialMonthlyImpactEur ?: 0.0
                val theoYearly = stats.officialYearlyImpactEur ?: 0.0
                val theoColor = if (official > 0.0) ForestColors.Amber else ForestColors.Mint

                Text(
                    text = "Oficiali metinė infliacija: $officialText %",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = theoColor
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (stats.monthlyExpenseBase > 0.0) {
                    Text(
                        text = "Teorinis poveikis dabartinėms išlaidoms (${Formatters.formatEur(stats.monthlyExpenseBase)}/mėn.): " +
                            "${formatSignedEurAmount(theoMonthly)}/mėn. (${formatSignedEurAmount(theoYearly)}/metus)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (theoMonthly > 0.0) ForestColors.Coral else ForestColors.Mint
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                val missing = (stats.minRequired - stats.matchedProductCount).coerceAtLeast(1)
                Text(
                    text = "Tiksliam asmeniniam palyginimui trūksta dar $missing sutampančių prekių (dabar: ${stats.matchedProductCount}/${stats.minRequired}). Galite įvesti savo krepšelį žemiau.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
            } else {
                Text(
                    text = strings.needMoreReceipts,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = ForestColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Lyginamos tik tos pačios prekės, pirktos abiem laikotarpiais: dabar tokių ${stats.matchedProductCount}, reikia bent ${stats.minRequired}. Arba susikurkite savo infliacijos krepšelį.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
            }
        } else {
            val pct = stats.headlinePercent ?: 0.0
            val monthly = stats.monthlyImpactEur ?: 0.0
            val yearly = stats.yearlyImpactEur ?: 0.0
            val accentColor = when {
                pct > 0.0 || monthly > 0.0 -> ForestColors.Coral
                pct < 0.0 || monthly < 0.0 -> ForestColors.Mint
                else -> ForestColors.TextPrimary
            }

            Text(
                text = formatSignedPercent(pct),
                style = MaterialTheme.typography.displaySmall,
                color = accentColor
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Poveikis: ${formatSignedEurAmount(monthly)}/mėn. (${formatSignedEurAmount(yearly)}/metus)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )

            // Palyginimas su oficialia metine infliacija (jei įvesta Nustatymuose)
            val official = stats.officialInflationPercent
            val deltaPp = stats.officialDeltaPp
            if (official != null && deltaPp != null) {
                Spacer(modifier = Modifier.height(8.dp))
                val officialFormatted = Formatters.formatCleanPercentLt(official)
                val deltaFormatted = formatOneDecimal(kotlin.math.abs(deltaPp))
                val (comparisonText, comparisonColor) = when {
                    deltaPp > 0.0 -> "Oficiali: $officialFormatted % · Tavo infliacija +$deltaFormatted p. p. didesnė" to ForestColors.Coral
                    deltaPp < 0.0 -> "Oficiali: $officialFormatted % · Tavo infliacija -$deltaFormatted p. p. mažesnė" to ForestColors.Mint
                    else -> "Oficiali: $officialFormatted % · Tavo infliacija sutampa su oficialia" to ForestColors.Mint
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = comparisonColor.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = comparisonText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = comparisonColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val sourceNote = when (stats.source) {
                InflationSource.USER_BASKET ->
                    "Jūsų krepšelis (${stats.basketItems.size} prek.): ${Formatters.formatEur(stats.basketOldMonthlyTotal)} → ${Formatters.formatEur(stats.basketNewMonthlyTotal)}/mėn."
                InflationSource.EXPECTED_PERCENT ->
                    "Pagal numatomą infliaciją nuo ${Formatters.formatEur(stats.monthlyExpenseBase)}/mėn. išlaidų"
                InflationSource.AUTO_RECEIPTS ->
                    "Palyginta ${stats.matchedProductCount} tų pačių prekių su ankstesniu laikotarpiu"
                InflationSource.INSUFFICIENT_DATA -> ""
            }
            if (sourceNote.isNotEmpty()) {
                Text(
                    text = sourceNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(gold.copy(alpha = 0.16f), emerald.copy(alpha = 0.14f))
                    )
                )
                .border(
                    1.dp,
                    Brush.linearGradient(listOf(gold.copy(alpha = 0.50f), emerald.copy(alpha = 0.30f))),
                    RoundedCornerShape(14.dp)
                )
                .pressScaleClickable(onClick = onOpenBasket)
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
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ---------- 2) Išleista per mėnesį ----------

@Composable
private fun MonthlySpendingCard(
    range: StatsRange,
    stats: MonthlySpendingStats
) {
    val strings = LocalAppStrings.current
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

    GlassCard(
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Text(
            text = cardTitle,
            style = MaterialTheme.typography.titleMedium,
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
                style = MaterialTheme.typography.displaySmall,
                color = ForestColors.TextPrimary
            )
            stats.percentChange?.let { pct ->
                val isIncrease = pct > 0.0
                val pillColor = if (isIncrease) ForestColors.Coral else ForestColors.Mint
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = pillColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${if (pct > 0) "+" else ""}${pct.roundToInt()} %",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = pillColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (range != StatsRange.ALL) {
            Text(
                text = "${strings.prevPeriodLabel}: ${Formatters.formatEur(stats.previousTotal)}",
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.TextSecondary
            )
        }

        // Pajamų ir išlaidų balansas (Taupymo norma), kai įvesta pajamų
        if (stats.incomeInPeriod > 0.0) {
            Spacer(modifier = Modifier.height(10.dp))
            val isPositive = stats.netBalance >= 0.0
            val balanceColor = if (isPositive) ForestColors.Mint else ForestColors.Coral
            val balanceText = if (isPositive) {
                val pct = (stats.savingsPercent ?: 0).coerceAtLeast(0)
                "Likutis: +${Formatters.formatEur(stats.netBalance)} (sutaupyta $pct %)"
            } else {
                "Deficitas: -${Formatters.formatEur(-stats.netBalance)}"
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = balanceColor.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = balanceText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = balanceColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

// ---------- 2b) Išlaidos pagal kategorijas (palyginimas su praėjusiu laikotarpiu) ----------

@Composable
private fun CategoryMoMCard(
    rows: List<CategoryMoMRow>,
    showComparison: Boolean
) {
    val maxCatAmt = remember(rows) { (rows.maxOfOrNull { it.currentAmount } ?: 1.0).coerceAtLeast(1.0) }
    val gold = ForestColors.ChampagneGold

    GlassCard(
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Text(
            text = "Išlaidos pagal kategorijas",
            style = MaterialTheme.typography.titleMedium,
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
                    color = ForestColors.CardBorder.copy(alpha = 0.45f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            val shareFraction = (row.currentAmount / maxCatAmt).toFloat().coerceIn(0.04f, 1f)
            val catColor = CategoryCatalog.colorFor(row.category)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ForestColors.TextPrimary
                    )
                    if (showComparison && row.percentChange != null) {
                        val pct = row.percentChange
                        val rounded = pct.roundToInt()
                        val (badgeText, badgeColor) = when {
                            rounded < 0 -> "↓ $rounded %" to ForestColors.Mint
                            rounded > 0 -> "↑ +$rounded %" to ForestColors.Coral
                            else -> "0 %" to ForestColors.TextSecondary
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                // Švytinti proporcinė kategorijos juostelė
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(shareFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(catColor.copy(alpha = 0.9f), gold.copy(alpha = 0.7f))
                                )
                            )
                    )
                }
            }
        }
    }
}

// ---------- 3) Krepšelio sudėtis ----------

@Composable
private fun BasketCompositionCard(stats: BasketCompositionStats) {
    val strings = LocalAppStrings.current
    var highlightedName by remember(stats.categories) { mutableStateOf<String?>(null) }
    val gold = ForestColors.ChampagneGold

    GlassCard(
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Text(
            text = strings.cardBasketTitle,
            style = MaterialTheme.typography.titleMedium,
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
            // Interaktyvi švytinti stiklinė segmentų juosta (palietus segmentą – sklandus išryškinimas)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(9.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                stats.categories.forEach { cat ->
                    val weight = cat.sharePercent.toFloat().coerceAtLeast(1.5f)
                    val isDimmed = highlightedName != null && highlightedName != cat.name
                    val segAlpha by animateFloatAsState(
                        targetValue = if (isDimmed) 0.30f else 0.92f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "basketSegAlpha_${cat.name}"
                    )
                    val baseColor = CategoryCatalog.basketGroupColor(cat.name)
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(baseColor.copy(alpha = segAlpha), baseColor.copy(alpha = segAlpha * 0.65f))
                                )
                            )
                            .pressScaleClickable(pressedScale = 0.96f) {
                                highlightedName = if (highlightedName == cat.name) null else cat.name
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stats.categories.forEach { cat ->
                    val squareColor = CategoryCatalog.basketGroupColor(cat.name)
                    val isSelected = highlightedName == cat.name
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) gold.copy(alpha = 0.12f) else Color.Transparent)
                            .pressScaleClickable(pressedScale = 0.98f) {
                                highlightedName = if (highlightedName == cat.name) null else cat.name
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(squareColor)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) gold else ForestColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${cat.sharePercent.roundToInt()} %",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.TextPrimary
                        )
                        cat.percentagePointDelta?.let { delta ->
                            val roundedDelta = delta.roundToInt()
                            val deltaColor = when {
                                roundedDelta > 0 -> ForestColors.Coral
                                roundedDelta < 0 -> ForestColors.Mint
                                else -> ForestColors.TextSecondary
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${if (roundedDelta > 0) "+" else ""}$roundedDelta p. p.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = deltaColor,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(64.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------- 4) Išlaidos pagal parduotuves (su švytinčiu stiklo žiedu centre) ----------

@Composable
private fun StoreSpendingCard(
    stats: StoreSpendingStats,
    totalRealDiscounts: Double,
    onStoreClick: (StoreSummary) -> Unit
) {
    val strings = LocalAppStrings.current
    val gold = ForestColors.ChampagneGold
    val emerald = ForestColors.Emerald
    var focusedStoreName by remember(stats.stores) { mutableStateOf<String?>(null) }
    val focusedStore = remember(stats.stores, focusedStoreName) {
        stats.stores.firstOrNull { it.storeName == focusedStoreName }
    }

    GlassCard(
        cornerRadius = 20.dp,
        goldAccentBorder = true,
        contentPadding = PaddingValues(18.dp)
    ) {
        Text(
            text = strings.cardStoresTitle,
            style = MaterialTheme.typography.titleMedium,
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(206.dp)
                        .pressScaleClickable(pressedScale = 0.97f) {
                            if (focusedStoreName != null) focusedStoreName = null
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 24.dp.toPx()
                        val glowStroke = 34.dp.toPx()
                        val pad = 18.dp.toPx()
                        val diameter = size.minDimension - pad * 2f
                        val topLeft = Offset(pad, pad)
                        val arcSize = Size(diameter, diameter)

                        // Vidinis šampaninio aukso stiklinis kontūras
                        drawCircle(
                            brush = Brush.sweepGradient(
                                listOf(gold.copy(alpha = 0.35f), emerald.copy(alpha = 0.25f), gold.copy(alpha = 0.35f))
                            ),
                            radius = diameter / 2f - strokeWidth / 2f - 4.dp.toPx(),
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
                            style = Stroke(width = strokeWidth)
                        )

                        var startAngle = -90f
                        stats.stores.forEach { store ->
                            val sweep = (store.shareOfTotal * 360f).coerceAtLeast(3f)
                            val isFocused = focusedStoreName == null || focusedStoreName == store.storeName
                            val segColor = Color(store.colorHex)
                            val activeAlpha = if (isFocused) 0.92f else 0.25f
                            val drawSweep = (sweep - 3.5f).coerceAtLeast(1.5f)

                            // Švytėjimo sluoksnis
                            if (isFocused) {
                                drawArc(
                                    color = segColor.copy(alpha = 0.22f),
                                    startAngle = startAngle,
                                    sweepAngle = drawSweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = glowStroke, cap = StrokeCap.Round)
                                )
                            }
                            // Pagrindinis stiklinis segmentas
                            drawArc(
                                color = segColor.copy(alpha = activeAlpha),
                                startAngle = startAngle,
                                sweepAngle = drawSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(
                                    width = if (focusedStoreName == store.storeName) strokeWidth + 4.dp.toPx() else strokeWidth,
                                    cap = StrokeCap.Round
                                )
                            )
                            startAngle += sweep
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        if (focusedStore != null) {
                            Text(
                                text = focusedStore.storeName,
                                style = MaterialTheme.typography.labelSmall,
                                color = gold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Formatters.formatEur(focusedStore.totalAmount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ForestColors.TextPrimary
                            )
                            Text(
                                text = "${(focusedStore.shareOfTotal * 100f).roundToInt()} % · ${formatKartai(focusedStore.tripCount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ForestColors.TextSecondary
                            )
                        } else {
                            Text(
                                text = Formatters.formatEur(stats.totalAmount),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = ForestColors.TextPrimary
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

            stats.stores.forEachIndexed { idx, store ->
                val storeColor = Color(store.colorHex)
                val isFocused = focusedStoreName == store.storeName
                if (idx > 0) {
                    HorizontalDivider(color = ForestColors.CardBorder.copy(alpha = 0.45f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isFocused) gold.copy(alpha = 0.12f) else Color.Transparent)
                        .pressScaleClickable(pressedScale = 0.98f) {
                            focusedStoreName = store.storeName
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
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Formatters.formatEur(store.totalAmount),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.TextPrimary
                        )
                        Text(
                            text = "${(store.shareOfTotal * 100f).roundToInt()} %",
                            style = MaterialTheme.typography.labelSmall,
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
                    .clip(RoundedCornerShape(12.dp))
                    .background(gold.copy(alpha = 0.14f))
                    .border(1.dp, gold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = gold
                )
            }
        }
    }
}

// ---------- 5) Pajamos ir išlaidos per 6 mėnesius (stikliniai stulpeliai + švytinti auksinė balanso kreivė) ----------

@Composable
private fun SixMonthCashflowCard(stats: SixMonthCashflowStats) {
    val strings = LocalAppStrings.current
    val axisColor = Color.White.copy(alpha = 0.12f)
    val incomeBarColor = ForestColors.Mint
    val emerald = ForestColors.Emerald
    val expenseBarColor = ForestColors.Coral
    val gold = ForestColors.ChampagneGold
    var selectedIdx by remember(stats.months.size) { mutableStateOf<Int?>(null) }

    GlassCard(
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Text(
            text = strings.cardCashflowTitle,
            style = MaterialTheme.typography.titleMedium,
            color = ForestColors.TextPrimary
        )

        val points = stats.months
        val inspected = selectedIdx?.takeIf { it in points.indices }?.let { points[it] }
        if (inspected != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF091610).copy(alpha = 0.65f))
                    .border(1.dp, gold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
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
                    style = MaterialTheme.typography.labelMedium,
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
                    .height(152.dp)
            ) {
                val count = points.size
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.28f).coerceAtMost(18.dp.toPx())
                val gap = 4.dp.toPx()
                val bottomY = size.height - 2.dp.toPx()
                val maxBarH = size.height - 14.dp.toPx()
                val radius = CornerRadius(5.dp.toPx(), 5.dp.toPx())

                drawLine(
                    color = axisColor,
                    start = Offset(0f, bottomY),
                    end = Offset(size.width, bottomY),
                    strokeWidth = 1.dp.toPx()
                )

                val trendCoords = mutableListOf<Offset>()

                points.forEachIndexed { idx, pt ->
                    val centerX = slotWidth * idx + slotWidth / 2f
                    val incH = ((pt.income / maxVal) * maxBarH).toFloat().coerceAtLeast(if (pt.income > 0) 6f else 0f)
                    val expH = ((pt.expenses / maxVal) * maxBarH).toFloat().coerceAtLeast(if (pt.expenses > 0) 6f else 0f)
                    val isDimmed = selectedIdx != null && selectedIdx != idx
                    val alphaMul = if (isDimmed) 0.35f else 1f

                    if (incH > 0f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    incomeBarColor.copy(alpha = 0.92f * alphaMul),
                                    emerald.copy(alpha = 0.32f * alphaMul)
                                ),
                                startY = bottomY - incH,
                                endY = bottomY
                            ),
                            topLeft = Offset(centerX - gap / 2f - barWidth, bottomY - incH),
                            size = Size(barWidth, incH),
                            cornerRadius = radius
                        )
                    }
                    if (expH > 0f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    expenseBarColor.copy(alpha = 0.90f * alphaMul),
                                    expenseBarColor.copy(alpha = 0.28f * alphaMul)
                                ),
                                startY = bottomY - expH,
                                endY = bottomY
                            ),
                            topLeft = Offset(centerX + gap / 2f, bottomY - expH),
                            size = Size(barWidth, expH),
                            cornerRadius = radius
                        )
                    }

                    // Šampaninio aukso kreivės taškas (pajamų ir išlaidų balanso tendencija)
                    val netNormalized = ((pt.net / maxVal).toFloat() * 0.45f + 0.50f).coerceIn(0.10f, 0.92f)
                    trendCoords.add(Offset(centerX, bottomY - netNormalized * maxBarH))
                }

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
                        color = gold.copy(alpha = 0.28f),
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = bezier,
                        color = gold.copy(alpha = 0.92f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    trendCoords.forEachIndexed { idx, pt ->
                        val active = selectedIdx == idx
                        drawCircle(
                            color = gold.copy(alpha = if (active) 0.45f else 0.22f),
                            radius = if (active) 7.dp.toPx() else 4.5.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = Color(0xFFFFF6DE),
                            radius = if (active) 3.dp.toPx() else 2.dp.toPx(),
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
                        netInt > 0 -> ForestColors.Mint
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
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) gold.copy(alpha = 0.14f) else Color.Transparent)
                            .pressScaleClickable(pressedScale = 0.94f) {
                                selectedIdx = if (selectedIdx == idx) null else idx
                            }
                            .padding(vertical = 3.dp),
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
                LegendSquare(color = ForestColors.Mint, label = strings.legendIncome)
                LegendSquare(color = ForestColors.Coral, label = strings.legendExpense)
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
                .clip(RoundedCornerShape(3.dp))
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

// ---------- 6) Nuolaidos ir lojalumo pinigai ----------

@Composable
private fun DiscountsLoyaltyCard(stats: DiscountsLoyaltyStats) {
    val strings = LocalAppStrings.current
    GlassCard(
        cornerRadius = 20.dp,
        goldAccentBorder = true,
        contentPadding = PaddingValues(18.dp)
    ) {
        Text(
            text = strings.cardDiscountsTitle,
            style = MaterialTheme.typography.titleMedium,
            color = ForestColors.TextPrimary
        )

        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryAmountRow(
                label = strings.savedDiscounts,
                value = Formatters.formatEur(stats.totalDiscountSaved),
                valueColor = ForestColors.Amber
            )
            SummaryAmountRow(
                label = strings.loyaltyUsed,
                value = Formatters.formatEur(stats.totalLoyaltyUsed),
                valueColor = ForestColors.Amber
            )
            SummaryAmountRow(
                label = strings.loyaltyEarned,
                value = "+${Formatters.formatEur(stats.totalLoyaltyEarned)}",
                valueColor = ForestColors.Mint
            )
        }

        if (stats.byStore.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = ForestColors.CardBorder)
            Spacer(modifier = Modifier.height(10.dp))

            stats.byStore.forEachIndexed { idx, store ->
                if (idx > 0) {
                    HorizontalDivider(
                        color = ForestColors.CardBorder,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = store.storeName,
                        style = MaterialTheme.typography.titleSmall,
                        color = ForestColors.TextPrimary
                    )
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
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ForestColors.Amber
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
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ForestColors.Amber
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
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ForestColors.Mint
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
            style = MaterialTheme.typography.titleMedium,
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
