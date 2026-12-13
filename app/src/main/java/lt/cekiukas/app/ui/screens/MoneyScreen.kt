package lt.cekiukas.app.ui.screens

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import lt.cekiukas.app.ui.components.ForestCard
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.components.PeriodSwitcher
import lt.cekiukas.app.ui.components.ScreenHeader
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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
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

        // 1) Mano infliacija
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

// ---------- 4 segmentų piliulės filtras ----------

@Composable
private fun RangeSegmentedPill(
    selected: StatsRange,
    onSelect: (StatsRange) -> Unit
) {
    val strings = LocalAppStrings.current
    val pillShape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(pillShape)
            .background(ForestColors.Card)
            .border(1.dp, ForestColors.CardBorder, pillShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        StatsRange.entries.forEach { range ->
            val isActive = range == selected
            val rangeLabel = when (range) {
                StatsRange.MONTH -> strings.rangeMonth
                StatsRange.THREE_MONTHS -> strings.range3Months
                StatsRange.YEAR -> strings.rangeYear
                StatsRange.ALL -> strings.rangeAll
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isActive) ForestColors.Mint else Color.Transparent)
                    .clickable { onSelect(range) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = rangeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isActive) ForestColors.OnAccent else ForestColors.TextSecondary,
                    maxLines = 1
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
    ForestCard(
        onClick = onOpenBasket,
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

        OutlinedButton(
            onClick = onOpenBasket,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = null,
                tint = ForestColors.Mint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = strings.manageBasketBtn,
                color = ForestColors.Mint,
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

    ForestCard(contentPadding = PaddingValues(18.dp)) {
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
    }
}

// ---------- 2b) Išlaidos pagal kategorijas (palyginimas su praėjusiu laikotarpiu) ----------

@Composable
private fun CategoryMoMCard(
    rows: List<CategoryMoMRow>,
    showComparison: Boolean
) {
    ForestCard(contentPadding = PaddingValues(18.dp)) {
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
        Spacer(modifier = Modifier.height(12.dp))

        rows.forEachIndexed { idx, row ->
            if (idx > 0) {
                HorizontalDivider(
                    color = ForestColors.CardBorder,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryIconCircle(
                    category = row.category,
                    size = 32.dp,
                    iconSize = 16.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = row.category,
                    style = MaterialTheme.typography.bodyMedium,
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
        }
    }
}

// ---------- 3) Krepšelio sudėtis ----------

@Composable
private fun BasketCompositionCard(stats: BasketCompositionStats) {
    val strings = LocalAppStrings.current
    ForestCard(contentPadding = PaddingValues(18.dp)) {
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
            // Stora horizontali daugiaspalvė užapvalinta juosta
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ForestColors.CardBorder),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                stats.categories.forEach { cat ->
                    val weight = cat.sharePercent.toFloat().coerceAtLeast(1.5f)
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .background(CategoryCatalog.basketGroupColor(cat.name))
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                stats.categories.forEach { cat ->
                    val squareColor = CategoryCatalog.basketGroupColor(cat.name)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                            color = ForestColors.TextPrimary,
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

// ---------- 4) Išlaidos pagal parduotuves ----------

@Composable
private fun StoreSpendingCard(
    stats: StoreSpendingStats,
    totalRealDiscounts: Double,
    onStoreClick: (StoreSummary) -> Unit
) {
    val strings = LocalAppStrings.current
    val trackBorderColor = ForestColors.CardBorder
    ForestCard(contentPadding = PaddingValues(18.dp)) {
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
                Box(modifier = Modifier.size(196.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 28.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                        val arcSize = Size(diameter, diameter)

                        drawArc(
                            color = trackBorderColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )

                        var startAngle = -90f
                        stats.stores.forEach { store ->
                            val sweep = (store.shareOfTotal * 360f).coerceAtLeast(2f)
                            drawArc(
                                color = Color(store.colorHex),
                                startAngle = startAngle,
                                sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            startAngle += sweep
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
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

            Spacer(modifier = Modifier.height(14.dp))

            stats.stores.forEachIndexed { idx, store ->
                val storeColor = Color(store.colorHex)
                if (idx > 0) {
                    HorizontalDivider(color = ForestColors.CardBorder)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onStoreClick(store) }
                        .padding(horizontal = 4.dp, vertical = 10.dp),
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
                            color = ForestColors.TextSecondary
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
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ForestColors.Amber.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                        color = ForestColors.Amber
                    )
                }
            }
        }
    }
}

// ---------- 5) Pajamos ir išlaidos per 6 mėnesius ----------

@Composable
private fun SixMonthCashflowCard(stats: SixMonthCashflowStats) {
    val strings = LocalAppStrings.current
    val axisColor = ForestColors.CardBorder
    val incomeBarColor = ForestColors.Mint
    val expenseBarColor = ForestColors.Coral
    ForestCard(contentPadding = PaddingValues(18.dp)) {
        Text(
            text = strings.cardCashflowTitle,
            style = MaterialTheme.typography.titleMedium,
            color = ForestColors.TextPrimary
        )

        Spacer(modifier = Modifier.height(16.dp))

        val points = stats.months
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
                    .height(145.dp)
            ) {
                val count = points.size
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.28f).coerceAtMost(18.dp.toPx())
                val gap = 4.dp.toPx()
                val bottomY = size.height - 2.dp.toPx()
                val maxBarH = size.height - 10.dp.toPx()
                val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

                drawLine(
                    color = axisColor,
                    start = Offset(0f, bottomY),
                    end = Offset(size.width, bottomY),
                    strokeWidth = 1.dp.toPx()
                )

                points.forEachIndexed { idx, pt ->
                    val centerX = slotWidth * idx + slotWidth / 2f
                    val incH = ((pt.income / maxVal) * maxBarH).toFloat().coerceAtLeast(if (pt.income > 0) 4f else 0f)
                    val expH = ((pt.expenses / maxVal) * maxBarH).toFloat().coerceAtLeast(if (pt.expenses > 0) 4f else 0f)

                    if (incH > 0f) {
                        drawRoundRect(
                            color = incomeBarColor,
                            topLeft = Offset(centerX - gap / 2f - barWidth, bottomY - incH),
                            size = Size(barWidth, incH),
                            cornerRadius = radius
                        )
                    }
                    if (expH > 0f) {
                        drawRoundRect(
                            color = expenseBarColor,
                            topLeft = Offset(centerX + gap / 2f, bottomY - expH),
                            size = Size(barWidth, expH),
                            cornerRadius = radius
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                points.forEach { pt ->
                    val netInt = pt.net.roundToInt()
                    val netColor = when {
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
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = pt.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ForestColors.TextSecondary,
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

            // Legenda apačioje: ■ Pajamos  ■ Išlaidos  Apačioje – likutis, €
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
                .clip(RoundedCornerShape(2.dp))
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
    ForestCard(contentPadding = PaddingValues(18.dp)) {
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
