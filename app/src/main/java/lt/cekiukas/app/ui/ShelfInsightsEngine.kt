package lt.cekiukas.app.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.model.ProductPriceNormalizer
import lt.cekiukas.app.data.model.StoreBrandResolver
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

// ---------- 1) Mano infliacija (3 mėn. dažniausių prekių krepšelio indeksas) ----------

data class ShelfInflationInsight(
    val hasEnoughData: Boolean = false,
    val productCount: Int = 0,
    val changePercent: Double = 0.0,
    val sparklineValues: List<Double> = emptyList()
)

// ---------- 2) Kur pigiausia (parduotuvių dvikova) ----------

data class StoreWinProduct(
    val productName: String,
    val bestUnitPrice: Double,
    val unitLabel: String,
    val runnerUpStore: String?,
    val runnerUpUnitPrice: Double?
)

data class StoreDuelEntry(
    val storeName: String,
    val winsCount: Int,
    val winningProducts: List<StoreWinProduct>
)

// ---------- 3) Pirkimo ritmas (laikas pirkti) ----------

data class PurchaseRhythmEntry(
    val productName: String,
    val avgIntervalDays: Int,
    val daysSinceLastPurchase: Int,
    val daysRemaining: Int,
    val isTimeToBuy: Boolean,
    val lastKnownPrice: Double,
    val unitLabel: String
)

data class ShelfInsightsState(
    val inflation: ShelfInflationInsight = ShelfInflationInsight(),
    val storeDuels: List<StoreDuelEntry> = emptyList(),
    val purchaseRhythms: List<PurchaseRhythmEntry> = emptyList()
)

private data class NormalizedPurchaseRow(
    val productKey: String,
    val displayName: String,
    val date: LocalDate,
    val storeKey: String,
    val storeDisplayName: String,
    val normalizedPrice: Double,
    val packPrice: Double,
    val unitLabel: String
)

/**
 * Fone (`Dispatchers.Default`) apskaičiuoja 3 „Lentynos“ apžvalgos korteles:
 * 1) „Mano infliacija“ (3 mėn. dažniausių konkrečių prekių krepšelio indeksas),
 * 2) „Kur pigiausia“ (parduotuvių dvikova pagal konkrečias prekes),
 * 3) „Pirkimo ritmas“ (reguliariai perkamų prekių likutis / „Laikas pirkti“).
 *
 * Išlaidos be čekio (`isWithoutReceipt == true`) griežtai neįtraukiamos.
 */
object ShelfInsightsEngine {

    suspend fun compute(
        receipts: List<ReceiptWithItems>,
        today: LocalDate = LocalDate.now()
    ): ShelfInsightsState = withContext(Dispatchers.Default) {
        val rows = extractNormalizedRows(receipts)
        if (rows.isEmpty()) return@withContext ShelfInsightsState()

        val inflation = computeBasketInflation3m(rows, today)
        val duels = computeStoreDuels(rows)
        val rhythms = computePurchaseRhythms(rows, today)

        ShelfInsightsState(
            inflation = inflation,
            storeDuels = duels,
            purchaseRhythms = rhythms
        )
    }

    private fun extractNormalizedRows(receipts: List<ReceiptWithItems>): List<NormalizedPurchaseRow> {
        val result = ArrayList<NormalizedPurchaseRow>()
        val locale = Locale.getDefault()

        for (rwi in receipts) {
            val receipt = rwi.receipt
            if (receipt.isWithoutReceipt) continue
            val storeClean = receipt.storeName.trim()
            if (storeClean.isBlank()) continue
            val canonicalStore = StoreBrandResolver.canonicalDisplayName(storeClean)
            val date = runCatching { LocalDate.parse(receipt.dateIso) }.getOrNull() ?: continue

            for (item in rwi.items) {
                if (item.name.isBlank() || item.price <= 0.0) continue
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
                if (info.normalizedPrice <= 0.0) continue
                val prodKey = info.specificName.trim().lowercase(locale)
                if (prodKey.isBlank()) continue

                result += NormalizedPurchaseRow(
                    productKey = prodKey,
                    displayName = info.specificName.trim(),
                    date = date,
                    storeKey = canonicalStore.lowercase(locale),
                    storeDisplayName = canonicalStore,
                    normalizedPrice = info.normalizedPrice,
                    packPrice = packPrice,
                    unitLabel = info.displayUnitLabel
                )
            }
        }
        return result
    }

    private fun computeBasketInflation3m(
        rows: List<NormalizedPurchaseRow>,
        today: LocalDate
    ): ShelfInflationInsight {
        val cutoff = today.minusMonths(3)
        val recent = rows.filter { !it.date.isBefore(cutoff) }
        if (recent.isEmpty()) return ShelfInflationInsight(hasEnoughData = false)

        // Atrinkti dažniausiai perkamas konkrečias prekes, pirktas bent 2 kartus per 3 mėn. (TOP 8–10)
        val recurringGroups = recent
            .groupBy { it.productKey }
            .values
            .filter { it.size >= 2 }
            .sortedByDescending { it.size }
            .take(10)

        if (recurringGroups.size < 3) {
            return ShelfInflationInsight(
                hasEnoughData = false,
                productCount = recurringGroups.size
            )
        }

        // Palyginti pirmąją (seniausią) ir paskutinę (naujausią) normalizuotą vieneto kainą
        var firstSum = 0.0
        var latestSum = 0.0
        val currentPriceByProduct = HashMap<String, Double>()
        val timelineEvents = ArrayList<Pair<LocalDate, Pair<String, Double>>>()

        for (group in recurringGroups) {
            val sorted = group.sortedBy { it.date }
            val firstPrice = sorted.first().normalizedPrice
            val latestPrice = sorted.last().normalizedPrice
            val key = sorted.first().productKey
            firstSum += firstPrice
            latestSum += latestPrice
            currentPriceByProduct[key] = firstPrice
            sorted.forEach { row ->
                timelineEvents += row.date to (key to row.normalizedPrice)
            }
        }

        if (firstSum <= 0.0) {
            return ShelfInflationInsight(hasEnoughData = false, productCount = recurringGroups.size)
        }

        val changePercent = ((latestSum - firstSum) / firstSum) * 100.0

        // Sukurti chronologinį krepšelio indekso sparkline (pradžia = 100.0)
        val sparkline = mutableListOf(100.0)
        val eventsByDate = timelineEvents.groupBy { it.first }.toSortedMap()
        for ((_, dayUpdates) in eventsByDate) {
            for ((_, update) in dayUpdates) {
                currentPriceByProduct[update.first] = update.second
            }
            val basketNow = currentPriceByProduct.values.sum()
            val indexVal = (basketNow / firstSum) * 100.0
            sparkline += indexVal
        }
        // Apribojame iki max 14 taškų gražiai ir sklandžiai kreivei
        val compactedSparkline = if (sparkline.size <= 14) {
            sparkline
        } else {
            val step = (sparkline.size - 1).toDouble() / 13.0
            (0..13).map { i -> sparkline[(i * step).roundToInt().coerceIn(0, sparkline.lastIndex)] }
        }

        return ShelfInflationInsight(
            hasEnoughData = true,
            productCount = recurringGroups.size,
            changePercent = changePercent,
            sparklineValues = compactedSparkline
        )
    }

    private fun computeStoreDuels(rows: List<NormalizedPurchaseRow>): List<StoreDuelEntry> {
        val winsByStore = HashMap<String, MutableList<StoreWinProduct>>()
        val displayStoreNameByKey = HashMap<String, String>()

        val byProduct = rows.groupBy { it.productKey }
        for ((_, prodRows) in byProduct) {
            val byStore = prodRows.groupBy { it.storeKey }
            if (byStore.size < 2) continue // Reikia bent 2 skirtingų parduotuvių

            val latestDisplay = prodRows.maxByOrNull { it.date }!!
            val storeAverages = byStore.map { (storeKey, storeRows) ->
                val latestName = storeRows.maxByOrNull { it.date }!!.storeDisplayName
                displayStoreNameByKey[storeKey] = latestName
                // Paskutinių iki 3 pirkimų vidutinė vieneto kaina parduotuvėje (tikslus ir stabilus palyginimas)
                val recentForStore = storeRows.sortedByDescending { it.date }.take(3)
                val avgPrice = recentForStore.map { it.normalizedPrice }.average()
                Triple(storeKey, latestName, avgPrice)
            }.sortedBy { it.third }

            val winner = storeAverages.first()
            val runnerUp = storeAverages.getOrNull(1)
            // Jei kainos identiškos (skirtumas < 0.005 €), nelaikome aiškia pergale
            if (runnerUp != null && (runnerUp.third - winner.third) < 0.005) continue

            val winProduct = StoreWinProduct(
                productName = latestDisplay.displayName,
                bestUnitPrice = winner.third,
                unitLabel = latestDisplay.unitLabel,
                runnerUpStore = runnerUp?.second,
                runnerUpUnitPrice = runnerUp?.third
            )
            winsByStore.getOrPut(winner.first) { mutableListOf() }.add(winProduct)
        }

        return winsByStore.entries
            .map { (storeKey, products) ->
                StoreDuelEntry(
                    storeName = displayStoreNameByKey[storeKey] ?: storeKey,
                    winsCount = products.size,
                    winningProducts = products.sortedBy { it.productName }
                )
            }
            .sortedWith(compareByDescending<StoreDuelEntry> { it.winsCount }.thenBy { it.storeName })
            .take(5)
    }

    private fun computePurchaseRhythms(
        rows: List<NormalizedPurchaseRow>,
        today: LocalDate
    ): List<PurchaseRhythmEntry> {
        val entries = mutableListOf<PurchaseRhythmEntry>()

        for ((_, prodRows) in rows.groupBy { it.productKey }) {
            val distinctDates = prodRows.map { it.date }.distinct().sorted()
            if (distinctDates.size < 3) continue // Reikia bent 3 pirkimų skirtingomis dienomis

            val totalSpanDays = ChronoUnit.DAYS.between(distinctDates.first(), distinctDates.last())
            if (totalSpanDays <= 0L) continue

            val avgInterval = (totalSpanDays.toDouble() / (distinctDates.size - 1))
                .roundToInt()
                .coerceAtLeast(1)

            val lastDate = distinctDates.last()
            val daysSinceLast = ChronoUnit.DAYS.between(lastDate, today).toInt().coerceAtLeast(0)
            val daysRemaining = avgInterval - daysSinceLast
            val latestRow = prodRows.maxByOrNull { it.date }!!

            entries += PurchaseRhythmEntry(
                productName = latestRow.displayName,
                avgIntervalDays = avgInterval,
                daysSinceLastPurchase = daysSinceLast,
                daysRemaining = daysRemaining,
                isTimeToBuy = daysSinceLast >= avgInterval,
                lastKnownPrice = latestRow.packPrice,
                unitLabel = latestRow.unitLabel
            )
        }

        return entries.sortedWith(
            compareBy<PurchaseRhythmEntry> { it.daysRemaining }
                .thenBy { it.avgIntervalDays }
                .thenBy { it.productName }
        )
    }
}
