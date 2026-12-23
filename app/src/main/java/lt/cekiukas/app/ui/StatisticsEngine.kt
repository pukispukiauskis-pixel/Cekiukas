package lt.cekiukas.app.ui

import lt.cekiukas.app.data.local.AppSettings
import lt.cekiukas.app.data.local.IncomeEntity
import lt.cekiukas.app.data.local.InflationItemEntity
import lt.cekiukas.app.data.local.ReceiptEntity
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.data.model.ProductDictionary
import lt.cekiukas.app.data.model.StoreBrandResolver
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt

enum class StatsRange(val label: String) {
    MONTH("Mėnuo"),
    THREE_MONTHS("3 mėn."),
    YEAR("Metai"),
    ALL("Viskas")
}

enum class InflationSource {
    USER_BASKET,
    EXPECTED_PERCENT,
    AUTO_RECEIPTS,
    INSUFFICIENT_DATA
}

data class InflationBasketItemUi(
    val entity: InflationItemEntity,
    val unitDiffEur: Double,
    val changePercent: Double,
    val oldMonthlyTotal: Double,
    val newMonthlyTotal: Double,
    val monthlyImpactEur: Double
)

data class InflationMover(
    val productName: String,
    val previousUnitPrice: Double,
    val currentUnitPrice: Double,
    val changePercent: Double
)

data class InflationStats(
    val source: InflationSource = InflationSource.INSUFFICIENT_DATA,
    val headlinePercent: Double? = null,
    val monthlyImpactEur: Double? = null,
    val yearlyImpactEur: Double? = null,
    val basketOldMonthlyTotal: Double = 0.0,
    val basketNewMonthlyTotal: Double = 0.0,
    val basketItems: List<InflationBasketItemUi> = emptyList(),
    val expectedInflationPercent: Double? = null,
    val officialInflationPercent: Double? = null,
    val officialDeltaPp: Double? = null,
    val officialMonthlyImpactEur: Double? = null,
    val officialYearlyImpactEur: Double? = null,
    val monthlyExpenseBase: Double = 0.0,
    val matchedProductCount: Int = 0,
    val minRequired: Int = 5,
    val allMovers: List<InflationMover> = emptyList()
) {
    val hasDisplayableInflation: Boolean
        get() = source != InflationSource.INSUFFICIENT_DATA
}

data class MonthlySpendingStats(
    val currentTotal: Double = 0.0,
    val previousTotal: Double = 0.0,
    val percentChange: Double? = null,
    val calculationModeLabel: String = "Tik sumokėti pinigai",
    val receiptCount: Int = 0,
    val incomeInPeriod: Double = 0.0
) {
    val netBalance: Double get() = round2(incomeInPeriod - currentTotal)
    val savingsPercent: Int?
        get() = if (incomeInPeriod > 0.0) {
            (((incomeInPeriod - currentTotal) / incomeInPeriod) * 100.0).roundToInt()
        } else {
            null
        }
}

data class YearlyMonthBar(
    val yearMonth: YearMonth,
    val shortLabel: String,
    val fullLabel: String,
    val totalAmount: Double,
    val byCategory: Map<String, Double>,
    val heatingFuelAmount: Double
)

data class BasketCategoryRow(
    val name: String,
    val amount: Double,
    val itemCount: Int,
    val sharePercent: Double,
    val percentagePointDelta: Double?
)

data class BasketCompositionStats(
    val totalAmount: Double = 0.0,
    val categories: List<BasketCategoryRow> = emptyList()
)

data class StoreSummary(
    val storeName: String,
    val tripCount: Int,
    val totalAmount: Double,
    val averageReceipt: Double,
    val shareOfTotal: Float,
    val colorHex: Long,
    val receipts: List<ReceiptWithItems> = emptyList()
)

data class StoreSpendingStats(
    val totalAmount: Double = 0.0,
    val totalTrips: Int = 0,
    val stores: List<StoreSummary> = emptyList()
)

data class MonthlyCashflowPoint(
    val shortLabel: String,
    val income: Double,
    val expenses: Double
) {
    val net: Double get() = round2(income - expenses)
}

data class SixMonthCashflowStats(
    val months: List<MonthlyCashflowPoint> = emptyList()
)

data class StoreDiscountSummary(
    val storeName: String,
    val discountSaved: Double,
    val loyaltyUsed: Double,
    val loyaltyEarned: Double
)

data class DiscountsLoyaltyStats(
    val totalDiscountSaved: Double = 0.0,
    val totalLoyaltyUsed: Double = 0.0,
    val totalLoyaltyEarned: Double = 0.0,
    val byStore: List<StoreDiscountSummary> = emptyList()
)

data class CategoryMoMRow(
    val category: String,
    val currentAmount: Double,
    val previousAmount: Double,
    val percentChange: Double?
)

data class StatisticsUiState(
    val range: StatsRange = StatsRange.MONTH,
    val periodStart: LocalDate = LocalDate.now(),
    val periodLabel: String = "",
    val showBasketComposition: Boolean = true,
    val inflation: InflationStats = InflationStats(),
    val spending: MonthlySpendingStats = MonthlySpendingStats(),
    val categorySpendingMoM: List<CategoryMoMRow> = emptyList(),
    val basket: BasketCompositionStats = BasketCompositionStats(),
    val stores: StoreSpendingStats = StoreSpendingStats(),
    val cashflow6m: SixMonthCashflowStats = SixMonthCashflowStats(),
    val yearlyBars: List<YearlyMonthBar> = emptyList(),
    val discountsLoyalty: DiscountsLoyaltyStats = DiscountsLoyaltyStats(),
    val expandedCategory: String? = null,
    val selectedStore: String? = null
)

object StatisticsEngine {

    private val shortMonthsLt = listOf(
        "saus.", "vas.", "kov.", "bal.", "geg.", "birž.",
        "liep.", "rugp.", "rugs.", "spal.", "lapk.", "gruo."
    )

    private val storePalette = listOf(
        0xFFE57373L,
        0xFF7BD8A8L,
        0xFFEBB44BL,
        0xFF42A5F5L,
        0xFFAB47BCL,
        0xFF26C6DAL,
        0xFFFFA726L,
        0xFF9CCC65L
    )

    fun effectiveReceiptCost(receipt: ReceiptEntity, includeLoyalty: Boolean): Double {
        return if (includeLoyalty) {
            round2(receipt.totalAmount + receipt.loyaltyUsed)
        } else {
            round2(receipt.totalAmount)
        }
    }

    fun build(
        anchorMonth: YearMonth,
        range: StatsRange,
        settings: AppSettings,
        receipts: List<ReceiptWithItems>,
        incomes: List<IncomeEntity>,
        inflationItems: List<InflationItemEntity>,
        expandedCategory: String?,
        selectedStore: String?
    ): StatisticsUiState {
        val startDay = settings.periodStartDay.coerceIn(1, 31)
        val includeLoyalty = settings.includeLoyaltyInSpending
        val datedReceipts = receipts.map { it to it.localDate() }
        val datedIncomes = incomes.map { it to it.localDate() }

        val (currentStart, currentEnd, prevStart, prevEnd, periodLabel) = when (range) {
            StatsRange.MONTH -> {
                val cs = BudgetPeriods.dateFor(anchorMonth, startDay)
                val ce = BudgetPeriods.endFor(anchorMonth, startDay)
                val pm = anchorMonth.minusMonths(1)
                val ps = BudgetPeriods.dateFor(pm, startDay)
                val pe = BudgetPeriods.endFor(pm, startDay)
                RangeWindow(cs, ce, ps, pe, Formatters.formatPeriodLt(cs, ce))
            }
            StatsRange.THREE_MONTHS -> {
                val startMonth = anchorMonth.minusMonths(2)
                val cs = BudgetPeriods.dateFor(startMonth, startDay)
                val ce = BudgetPeriods.endFor(anchorMonth, startDay)
                val ps = BudgetPeriods.dateFor(startMonth.minusMonths(3), startDay)
                val pe = BudgetPeriods.endFor(startMonth.minusMonths(1), startDay)
                RangeWindow(cs, ce, ps, pe, Formatters.formatPeriodLt(cs, ce))
            }
            StatsRange.YEAR -> {
                val startMonth = anchorMonth.minusMonths(11)
                val cs = BudgetPeriods.dateFor(startMonth, startDay)
                val ce = BudgetPeriods.endFor(anchorMonth, startDay)
                val ps = BudgetPeriods.dateFor(startMonth.minusMonths(12), startDay)
                val pe = BudgetPeriods.endFor(startMonth.minusMonths(1), startDay)
                RangeWindow(cs, ce, ps, pe, Formatters.formatPeriodLt(cs, ce))
            }
            StatsRange.ALL -> {
                val allDates = datedReceipts.map { it.second }
                val minDate = allDates.minOrNull() ?: LocalDate.now()
                val maxDate = allDates.maxOrNull() ?: LocalDate.now()
                RangeWindow(minDate, maxDate, null, null, "Visas laikotarpis")
            }
        }

        val currentReceipts = if (range == StatsRange.ALL) {
            datedReceipts
        } else {
            datedReceipts.filter { (_, d) -> !d.isBefore(currentStart) && !d.isAfter(currentEnd) }
        }

        val previousReceipts = if (prevStart != null && prevEnd != null) {
            datedReceipts.filter { (_, d) -> !d.isBefore(prevStart) && !d.isAfter(prevEnd) }
        } else {
            val sorted = datedReceipts.sortedBy { it.second }
            if (sorted.size >= 2) sorted.take(sorted.size / 2) else emptyList()
        }

        val inflationCurrentSource = if (range == StatsRange.ALL) {
            val sorted = datedReceipts.sortedBy { it.second }
            if (sorted.size >= 2) sorted.drop(sorted.size / 2) else sorted
        } else {
            currentReceipts
        }

        val currentTotal = round2(currentReceipts.sumOf { (r, _) -> effectiveReceiptCost(r.receipt, includeLoyalty) })
        val previousTotal = if (range == StatsRange.ALL) {
            0.0
        } else {
            round2(previousReceipts.sumOf { (r, _) -> effectiveReceiptCost(r.receipt, includeLoyalty) })
        }

        // Compute monthly expense base for projecting expected inflation %
        val anchorStart = BudgetPeriods.dateFor(anchorMonth, startDay)
        val anchorEnd = BudgetPeriods.endFor(anchorMonth, startDay)
        val anchorMonthSpent = datedReceipts
            .filter { (_, d) -> !d.isBefore(anchorStart) && !d.isAfter(anchorEnd) }
            .sumOf { (r, _) -> effectiveReceiptCost(r.receipt, includeLoyalty) }
        val monthlyExpenseBase = when {
            anchorMonthSpent > 0.0 -> round2(anchorMonthSpent)
            previousTotal > 0.0 -> round2(previousTotal)
            else -> {
                val allTotal = datedReceipts.sumOf { (r, _) -> effectiveReceiptCost(r.receipt, includeLoyalty) }
                val distinctMonths = datedReceipts.map { YearMonth.from(it.second) }.distinct().size.coerceAtLeast(1)
                round2(allTotal / distinctMonths)
            }
        }

        val inflation = computeInflation(
            currentReceipts = inflationCurrentSource.map { it.first },
            previousReceipts = previousReceipts.map { it.first },
            userBasket = inflationItems,
            expectedInflationPercent = settings.expectedInflationPercent,
            officialInflationPercent = settings.officialAnnualInflationPercent,
            monthlyExpenseBase = monthlyExpenseBase
        )

        val percentChange: Double? = when {
            range == StatsRange.ALL -> null
            previousTotal > 0.0 -> round1(((currentTotal - previousTotal) / previousTotal) * 100.0)
            currentTotal > 0.0 -> 100.0
            else -> null
        }

        val incomeInPeriod = if (range == StatsRange.ALL) {
            round2(datedIncomes.sumOf { it.first.amount })
        } else {
            round2(
                datedIncomes
                    .filter { (_, d) -> !d.isBefore(currentStart) && !d.isAfter(currentEnd) }
                    .sumOf { it.first.amount }
            )
        }

        val spending = MonthlySpendingStats(
            currentTotal = currentTotal,
            previousTotal = previousTotal,
            percentChange = percentChange,
            calculationModeLabel = if (includeLoyalty) "Įskaitant lojalumo pinigus" else "Tik sumokėti pinigai",
            receiptCount = currentReceipts.size,
            incomeInPeriod = incomeInPeriod
        )

        val yearlyBars = computeYearlyBars(
            anchorMonth = anchorMonth,
            startDay = startDay,
            includeLoyalty = includeLoyalty,
            datedReceipts = datedReceipts
        )

        val basket = computeBasket(
            currentReceipts = currentReceipts.map { it.first },
            previousReceipts = if (range == StatsRange.ALL) emptyList() else previousReceipts.map { it.first }
        )

        val stores = computeStores(
            receipts = currentReceipts.map { it.first },
            includeLoyalty = includeLoyalty
        )

        val cashflow6m = computeSixMonthCashflow(
            anchorMonth = anchorMonth,
            startDay = startDay,
            includeLoyalty = includeLoyalty,
            datedReceipts = datedReceipts,
            datedIncomes = datedIncomes
        )

        val discountsLoyalty = computeDiscountsLoyalty(currentReceipts.map { it.first })

        val categoryMoM = computeCategoryMoM(
            currentReceipts = currentReceipts.map { it.first },
            previousReceipts = if (range == StatsRange.ALL) emptyList() else previousReceipts.map { it.first }
        )

        return StatisticsUiState(
            range = range,
            periodStart = currentStart,
            periodLabel = periodLabel,
            showBasketComposition = settings.showBasketComposition,
            inflation = inflation,
            spending = spending,
            categorySpendingMoM = categoryMoM,
            basket = basket,
            stores = stores,
            cashflow6m = cashflow6m,
            yearlyBars = yearlyBars,
            discountsLoyalty = discountsLoyalty,
            expandedCategory = expandedCategory,
            selectedStore = selectedStore
        )
    }

    private fun computeCategoryMoM(
        currentReceipts: List<ReceiptWithItems>,
        previousReceipts: List<ReceiptWithItems>
    ): List<CategoryMoMRow> {
        val currentByCat = currentReceipts
            .flatMap { it.items }
            .groupBy { CategoryCatalog.normalizeCategory(it.category) }
            .mapValues { (_, list) -> round2(list.sumOf { it.price }) }

        val prevByCat = previousReceipts
            .flatMap { it.items }
            .groupBy { CategoryCatalog.normalizeCategory(it.category) }
            .mapValues { (_, list) -> round2(list.sumOf { it.price }) }

        return currentByCat.entries
            .filter { it.value > 0.0 }
            .map { (cat, currAmt) ->
                val prevAmt = prevByCat[cat] ?: 0.0
                val pct = if (prevAmt > 0.0) {
                    round1(((currAmt - prevAmt) / prevAmt) * 100.0)
                } else {
                    null
                }
                CategoryMoMRow(
                    category = cat,
                    currentAmount = currAmt,
                    previousAmount = prevAmt,
                    percentChange = pct
                )
            }
            .sortedByDescending { it.currentAmount }
    }

    private data class RangeWindow(
        val currentStart: LocalDate,
        val currentEnd: LocalDate,
        val prevStart: LocalDate?,
        val prevEnd: LocalDate?,
        val label: String
    )

    private fun computeInflation(
        currentReceipts: List<ReceiptWithItems>,
        previousReceipts: List<ReceiptWithItems>,
        userBasket: List<InflationItemEntity>,
        expectedInflationPercent: Double?,
        officialInflationPercent: Double?,
        monthlyExpenseBase: Double
    ): InflationStats {
        fun averageUnitPrices(list: List<ReceiptWithItems>): Map<String, Pair<String, Double>> {
            val grouped = mutableMapOf<String, MutableList<Pair<String, Double>>>()
            for (r in list) {
                for (item in r.items) {
                    val key = ProductDictionary.normalizeProductKey(item.name)
                    if (key.length < 2 || item.price <= 0.0) continue
                    val qty = if (item.quantity > 0.0) item.quantity else 1.0
                    val unitPrice = item.price / qty
                    grouped.getOrPut(key) { mutableListOf() }.add(item.name.trim() to unitPrice)
                }
            }
            return grouped.mapValues { (_, entries) ->
                entries.last().first to entries.map { it.second }.average()
            }
        }

        val currentPrices = averageUnitPrices(currentReceipts)
        val prevPrices = averageUnitPrices(previousReceipts)

        val movers = currentPrices.mapNotNull { (key, cur) ->
            val prev = prevPrices[key] ?: return@mapNotNull null
            if (prev.second <= 0.0) return@mapNotNull null
            val pct = ((cur.second - prev.second) / prev.second) * 100.0
            InflationMover(
                productName = cur.first,
                previousUnitPrice = round2(prev.second),
                currentUnitPrice = round2(cur.second),
                changePercent = round1(pct)
            )
        }.sortedByDescending { abs(it.changePercent) }

        val basketUiItems = userBasket.map { item ->
            val qty = item.monthlyQuantity.coerceAtLeast(0.01)
            val oldMonthly = round2(item.basePrice * qty)
            val newMonthly = round2(item.currentPrice * qty)
            val unitDiff = round2(item.currentPrice - item.basePrice)
            val monthlyImpact = round2(newMonthly - oldMonthly)
            val pct = if (item.basePrice > 0.0) {
                round1(((item.currentPrice - item.basePrice) / item.basePrice) * 100.0)
            } else {
                0.0
            }
            InflationBasketItemUi(
                entity = item,
                unitDiffEur = unitDiff,
                changePercent = pct,
                oldMonthlyTotal = oldMonthly,
                newMonthlyTotal = newMonthly,
                monthlyImpactEur = monthlyImpact
            )
        }.sortedByDescending { abs(it.monthlyImpactEur) }

        val basketOldTotal = round2(basketUiItems.sumOf { it.oldMonthlyTotal })
        val basketNewTotal = round2(basketUiItems.sumOf { it.newMonthlyTotal })

        val officialMonthlyImpact = officialInflationPercent?.let { pct ->
            round2(monthlyExpenseBase * (pct / 100.0))
        }
        val officialYearlyImpact = officialMonthlyImpact?.let { round2(it * 12.0) }

        return when {
            basketUiItems.isNotEmpty() -> {
                val monthlyImpact = round2(basketNewTotal - basketOldTotal)
                val yearlyImpact = round2(monthlyImpact * 12.0)
                val pct = if (basketOldTotal > 0.0) {
                    round1(((basketNewTotal - basketOldTotal) / basketOldTotal) * 100.0)
                } else {
                    0.0
                }
                val deltaPp = officialInflationPercent?.let { round1(pct - it) }
                InflationStats(
                    source = InflationSource.USER_BASKET,
                    headlinePercent = pct,
                    monthlyImpactEur = monthlyImpact,
                    yearlyImpactEur = yearlyImpact,
                    basketOldMonthlyTotal = basketOldTotal,
                    basketNewMonthlyTotal = basketNewTotal,
                    basketItems = basketUiItems,
                    expectedInflationPercent = expectedInflationPercent,
                    officialInflationPercent = officialInflationPercent,
                    officialDeltaPp = deltaPp,
                    officialMonthlyImpactEur = officialMonthlyImpact,
                    officialYearlyImpactEur = officialYearlyImpact,
                    monthlyExpenseBase = monthlyExpenseBase,
                    matchedProductCount = movers.size,
                    minRequired = 5,
                    allMovers = movers
                )
            }

            expectedInflationPercent != null -> {
                val roundedExp = round1(expectedInflationPercent)
                val monthlyImpact = round2(monthlyExpenseBase * (expectedInflationPercent / 100.0))
                val yearlyImpact = round2(monthlyImpact * 12.0)
                val deltaPp = officialInflationPercent?.let { round1(roundedExp - it) }
                InflationStats(
                    source = InflationSource.EXPECTED_PERCENT,
                    headlinePercent = roundedExp,
                    monthlyImpactEur = monthlyImpact,
                    yearlyImpactEur = yearlyImpact,
                    basketOldMonthlyTotal = monthlyExpenseBase,
                    basketNewMonthlyTotal = round2(monthlyExpenseBase + monthlyImpact),
                    basketItems = emptyList(),
                    expectedInflationPercent = expectedInflationPercent,
                    officialInflationPercent = officialInflationPercent,
                    officialDeltaPp = deltaPp,
                    officialMonthlyImpactEur = officialMonthlyImpact,
                    officialYearlyImpactEur = officialYearlyImpact,
                    monthlyExpenseBase = monthlyExpenseBase,
                    matchedProductCount = movers.size,
                    minRequired = 5,
                    allMovers = movers
                )
            }

            movers.size >= 5 -> {
                val overall = round1(movers.map { it.changePercent }.average())
                val monthlyImpact = round2(monthlyExpenseBase * (overall / 100.0))
                val yearlyImpact = round2(monthlyImpact * 12.0)
                val deltaPp = officialInflationPercent?.let { round1(overall - it) }
                InflationStats(
                    source = InflationSource.AUTO_RECEIPTS,
                    headlinePercent = overall,
                    monthlyImpactEur = monthlyImpact,
                    yearlyImpactEur = yearlyImpact,
                    basketOldMonthlyTotal = monthlyExpenseBase,
                    basketNewMonthlyTotal = round2(monthlyExpenseBase + monthlyImpact),
                    basketItems = emptyList(),
                    expectedInflationPercent = null,
                    officialInflationPercent = officialInflationPercent,
                    officialDeltaPp = deltaPp,
                    officialMonthlyImpactEur = officialMonthlyImpact,
                    officialYearlyImpactEur = officialYearlyImpact,
                    monthlyExpenseBase = monthlyExpenseBase,
                    matchedProductCount = movers.size,
                    minRequired = 5,
                    allMovers = movers
                )
            }

            else -> {
                InflationStats(
                    source = InflationSource.INSUFFICIENT_DATA,
                    headlinePercent = null,
                    monthlyImpactEur = null,
                    yearlyImpactEur = null,
                    basketOldMonthlyTotal = 0.0,
                    basketNewMonthlyTotal = 0.0,
                    basketItems = emptyList(),
                    expectedInflationPercent = null,
                    officialInflationPercent = officialInflationPercent,
                    officialDeltaPp = null,
                    officialMonthlyImpactEur = officialMonthlyImpact,
                    officialYearlyImpactEur = officialYearlyImpact,
                    monthlyExpenseBase = monthlyExpenseBase,
                    matchedProductCount = movers.size,
                    minRequired = 5,
                    allMovers = movers
                )
            }
        }
    }

    private fun computeBasket(
        currentReceipts: List<ReceiptWithItems>,
        previousReceipts: List<ReceiptWithItems>
    ): BasketCompositionStats {
        fun toBasketPairs(list: List<ReceiptWithItems>) = list
            .flatMap { it.items }
            .mapNotNull { item ->
                val group = CategoryCatalog.resolveBasketGroup(item.category, item.subcategory)
                    ?: return@mapNotNull null
                group to item
            }

        val currentBasket = toBasketPairs(currentReceipts)
        val prevBasket = toBasketPairs(previousReceipts)

        val currentGrand = currentBasket.sumOf { it.second.price }
        val prevGrand = prevBasket.sumOf { it.second.price }

        val prevShareByGroup: Map<String, Double> = if (prevGrand > 0.0) {
            prevBasket
                .groupBy { it.first }
                .mapValues { (_, list) -> (list.sumOf { it.second.price } / prevGrand) * 100.0 }
        } else {
            emptyMap()
        }

        if (currentBasket.isEmpty() || currentGrand <= 0.0) {
            return BasketCompositionStats(totalAmount = 0.0, categories = emptyList())
        }

        val rows = currentBasket
            .groupBy { it.first }
            .map { (groupName, entries) ->
                val groupTotal = entries.sumOf { it.second.price }
                val sharePct = (groupTotal / currentGrand) * 100.0
                val deltaPp: Double? = if (prevGrand > 0.0) {
                    val prevPct = prevShareByGroup[groupName] ?: 0.0
                    round1(sharePct - prevPct)
                } else {
                    // When previous period has 0 basket items, delta vs 0% equals +sharePct
                    round1(sharePct)
                }
                BasketCategoryRow(
                    name = groupName,
                    amount = round2(groupTotal),
                    itemCount = entries.size,
                    sharePercent = round1(sharePct),
                    percentagePointDelta = deltaPp
                )
            }
            .sortedByDescending { it.amount }

        return BasketCompositionStats(
            totalAmount = round2(currentGrand),
            categories = rows
        )
    }

    private fun computeStores(
        receipts: List<ReceiptWithItems>,
        includeLoyalty: Boolean
    ): StoreSpendingStats {
        if (receipts.isEmpty()) return StoreSpendingStats()
        val grandTotal = receipts.sumOf { effectiveReceiptCost(it.receipt, includeLoyalty) }
        val denom = grandTotal.coerceAtLeast(0.01)

        val grouped = receipts
            .groupBy { StoreBrandResolver.canonicalDisplayName(it.receipt.storeName) }
            .entries
            .map { (name, list) ->
                val sum = list.sumOf { effectiveReceiptCost(it.receipt, includeLoyalty) }
                Triple(name, list.sortedByDescending { it.receipt.dateIso }, sum)
            }
            .sortedByDescending { it.third }
            .mapIndexed { idx, (name, list, sum) ->
                StoreSummary(
                    storeName = name,
                    tripCount = list.size,
                    totalAmount = round2(sum),
                    averageReceipt = round2(sum / list.size.coerceAtLeast(1)),
                    shareOfTotal = (sum / denom).toFloat().coerceIn(0f, 1f),
                    colorHex = storePalette[idx % storePalette.size],
                    receipts = list
                )
            }

        return StoreSpendingStats(
            totalAmount = round2(grandTotal),
            totalTrips = receipts.size,
            stores = grouped
        )
    }

    private fun computeYearlyBars(
        anchorMonth: YearMonth,
        startDay: Int,
        includeLoyalty: Boolean,
        datedReceipts: List<Pair<ReceiptWithItems, LocalDate>>
    ): List<YearlyMonthBar> {
        val fullMonthsLt = listOf(
            "sausis", "vasaris", "kovas", "balandis", "gegužė", "birželis",
            "liepa", "rugpjūtis", "rugsėjis", "spalis", "lapkritis", "gruodis"
        )
        // Kiek mėnesių rodyti (6–12, pagal tai kiek yra duomenų)
        val earliestReceiptMonth = datedReceipts.minOfOrNull { BudgetPeriods.anchorMonthFor(it.second, startDay) }
        val monthsSpan = if (earliestReceiptMonth != null && !earliestReceiptMonth.isAfter(anchorMonth)) {
            val diff = ((anchorMonth.year - earliestReceiptMonth.year) * 12) +
                (anchorMonth.monthValue - earliestReceiptMonth.monthValue) + 1
            diff.coerceIn(6, 12)
        } else {
            6
        }

        return ((monthsSpan - 1) downTo 0).map { offset ->
            val ym = anchorMonth.minusMonths(offset.toLong())
            val start = BudgetPeriods.dateFor(ym, startDay)
            val end = BudgetPeriods.endFor(ym, startDay)
            val monthReceipts = datedReceipts.filter { (_, d) -> !d.isBefore(start) && !d.isAfter(end) }

            val total = round2(monthReceipts.sumOf { (r, _) -> effectiveReceiptCost(r.receipt, includeLoyalty) })
            val catTotals = LinkedHashMap<String, Double>()
            var heatingFuelTotal = 0.0

            for ((rwi, _) in monthReceipts) {
                val cost = effectiveReceiptCost(rwi.receipt, includeLoyalty)
                if (rwi.items.isEmpty()) {
                    val cat = rwi.resolvePrimaryCategory()
                    catTotals[cat] = round2((catTotals[cat] ?: 0.0) + cost)
                } else {
                    val itemsSum = rwi.items.sumOf { it.price }
                    val scale = if (itemsSum > 0.0) cost / itemsSum else 1.0
                    for (item in rwi.items) {
                        val cat = CategoryCatalog.normalizeCategory(item.category)
                        val adjusted = item.price * scale
                        catTotals[cat] = round2((catTotals[cat] ?: 0.0) + adjusted)

                        val subLower = item.subcategory.lowercase()
                        val nameLower = item.name.lowercase()
                        val isHeatingFuel = subLower.contains("šild") || subLower.contains("sild") ||
                            subLower.contains("malk") || subLower.contains("durp") ||
                            subLower.contains("angli") || subLower.contains("duj") ||
                            nameLower.contains("malk") || nameLower.contains("durp") ||
                            nameLower.contains("angli") || nameLower.contains("briket") ||
                            nameLower.contains("granul")
                        if (isHeatingFuel) {
                            heatingFuelTotal += adjusted
                        }
                    }
                }
            }

            YearlyMonthBar(
                yearMonth = ym,
                shortLabel = shortMonthsLt[(ym.monthValue - 1).coerceIn(0, 11)],
                fullLabel = "${ym.year} m. ${fullMonthsLt[(ym.monthValue - 1).coerceIn(0, 11)]}",
                totalAmount = total,
                byCategory = catTotals,
                heatingFuelAmount = round2(heatingFuelTotal)
            )
        }
    }

    private fun computeSixMonthCashflow(
        anchorMonth: YearMonth,
        startDay: Int,
        includeLoyalty: Boolean,
        datedReceipts: List<Pair<ReceiptWithItems, LocalDate>>,
        datedIncomes: List<Pair<IncomeEntity, LocalDate>>
    ): SixMonthCashflowStats {
        val points = (5 downTo 0).map { offset ->
            val ym = anchorMonth.minusMonths(offset.toLong())
            val start = BudgetPeriods.dateFor(ym, startDay)
            val end = BudgetPeriods.endFor(ym, startDay)

            val expenses = datedReceipts
                .filter { (_, d) -> !d.isBefore(start) && !d.isAfter(end) }
                .sumOf { (r, _) -> effectiveReceiptCost(r.receipt, includeLoyalty) }
            val income = datedIncomes
                .filter { (_, d) -> !d.isBefore(start) && !d.isAfter(end) }
                .sumOf { (i, _) -> i.amount }

            MonthlyCashflowPoint(
                shortLabel = shortMonthsLt[ym.monthValue - 1],
                income = round2(income),
                expenses = round2(expenses)
            )
        }
        return SixMonthCashflowStats(months = points)
    }

    private fun computeDiscountsLoyalty(receipts: List<ReceiptWithItems>): DiscountsLoyaltyStats {
        val totalDiscount = round2(receipts.sumOf { it.receipt.discountSaved })
        val totalUsed = round2(receipts.sumOf { it.receipt.loyaltyUsed })
        val totalEarned = round2(receipts.sumOf { it.receipt.loyaltyEarned })

        val byStore = receipts
            .groupBy { it.receipt.storeName.trim().ifBlank { "Parduotuvė" } }
            .map { (name, list) ->
                StoreDiscountSummary(
                    storeName = name,
                    discountSaved = round2(list.sumOf { it.receipt.discountSaved }),
                    loyaltyUsed = round2(list.sumOf { it.receipt.loyaltyUsed }),
                    loyaltyEarned = round2(list.sumOf { it.receipt.loyaltyEarned })
                )
            }
            .filter { it.discountSaved > 0.0 || it.loyaltyUsed > 0.0 || it.loyaltyEarned > 0.0 }
            .sortedByDescending { it.discountSaved + it.loyaltyUsed + it.loyaltyEarned }

        return DiscountsLoyaltyStats(
            totalDiscountSaved = totalDiscount,
            totalLoyaltyUsed = totalUsed,
            totalLoyaltyEarned = totalEarned,
            byStore = byStore
        )
    }

    private fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0
    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}

private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
