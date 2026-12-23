package lt.cekiukas.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.ui.BudgetSummary
import lt.cekiukas.app.ui.components.GlassCard
import lt.cekiukas.app.ui.components.pressScaleClickable
import lt.cekiukas.app.ui.resolvePrimaryCategory
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Viena lokaliai (be API tokenų) iš Room DB apskaičiuota DI įžvalgos skaidrė.
 */
data class LocalInsightSlide(
    val badge: String,
    val headline: String,
    val spokenText: String
)

private data class AssistantChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val isError: Boolean = false
)

/**
 * Skaičiuoja 4 trumpas, realiais Room DB duomenimis pagrįstas įžvalgas (0 API tokenų!):
 * 1. Didžiausia mėnesio išlaidų kategorija ir jos dalis (%),
 * 2. Šį mėnesį sutaupyta nuolaidomis suma,
 * 3. Dabartinis išlaidų tempas (€/d.) ir prognozuojamas mėnesio likutis,
 * 4. Pastebėtas kainų pokytis arba brangiausias mėnesio pirkinys.
 */
internal fun computeLocalInsightSlides(
    allReceipts: List<ReceiptWithItems>,
    budget: BudgetSummary,
    periodStart: LocalDate,
    periodEnd: LocalDate,
    today: LocalDate
): List<LocalInsightSlide> {
    val periodReceipts = allReceipts.filter { rwi ->
        val d = runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrNull()
        d != null && !d.isBefore(periodStart) && !d.isAfter(periodEnd)
    }

    val periodTotal = periodReceipts.sumOf { it.receipt.totalAmount }

    // 1. Didžiausia mėnesio išlaidų kategorija ir jos dalis (%)
    val categoryTotals = mutableMapOf<String, Double>()
    periodReceipts.forEach { rwi ->
        if (rwi.items.isNotEmpty()) {
            rwi.items.forEach { item ->
                val cat = CategoryCatalog.normalizeCategory(item.category)
                categoryTotals[cat] = (categoryTotals[cat] ?: 0.0) + item.price
            }
        } else {
            val cat = rwi.resolvePrimaryCategory()
            categoryTotals[cat] = (categoryTotals[cat] ?: 0.0) + rwi.receipt.totalAmount
        }
    }
    val topCat = categoryTotals.maxByOrNull { it.value }
    val catSumBase = categoryTotals.values.sum().coerceAtLeast(periodTotal)
    val slide1 = if (topCat != null && catSumBase > 0.0) {
        val sharePct = ((topCat.value / catSumBase) * 100.0).roundToInt().coerceIn(1, 100)
        val txt = "Didžiausia kategorija: ${topCat.key} – $sharePct % (${Formatters.formatEur(topCat.value)})"
        LocalInsightSlide("Kategorija", txt, txt)
    } else {
        val txt = "Nuskenuokite čekį – parodysiu didžiausią mėnesio išlaidų kategoriją"
        LocalInsightSlide("Kategorija", txt, txt)
    }

    // 2. Šį mėnesį sutaupyta nuolaidomis suma
    val discountsSaved = periodReceipts.sumOf { rwi ->
        rwi.receipt.discountSaved.coerceAtLeast(0.0) + rwi.receipt.loyaltyUsed.coerceAtLeast(0.0)
    }
    val slide2 = if (discountsSaved > 0.0) {
        val txt = "Šį mėnesį nuolaidomis sutaupyta ${Formatters.formatEur(discountsSaved)}"
        LocalInsightSlide("Nuolaidos", txt, txt)
    } else if (periodReceipts.isNotEmpty()) {
        val txt = "Šį mėnesį nuolaidų dar nefiksuota (${periodReceipts.size} įraš.)"
        LocalInsightSlide("Nuolaidos", txt, txt)
    } else {
        val txt = "Čekiuose esančios nuolaidos ir lojalumas skaičiuojami automatiškai"
        LocalInsightSlide("Nuolaidos", txt, txt)
    }

    // 3. Dabartinis išlaidų tempas (€/d.) ir prognozuojamas mėnesio likutis
    val totalDays = (ChronoUnit.DAYS.between(periodStart, periodEnd).toInt() + 1).coerceAtLeast(1)
    val elapsedDays = when {
        today.isBefore(periodStart) -> 1
        today.isAfter(periodEnd) -> totalDays
        else -> (ChronoUnit.DAYS.between(periodStart, today).toInt() + 1).coerceIn(1, totalDays)
    }
    val dailyPace = if (budget.spent > 0.0) budget.spent / elapsedDays.toDouble() else 0.0
    val slide3 = when {
        budget.spent > 0.0 && budget.projectedEndBalance != null -> {
            val proj = budget.projectedEndBalance
            val sign = if (proj >= 0.0) "+" else "-"
            val txt = "Tempas ~${Formatters.formatEur(dailyPace)}/d. · prognozė $sign${Formatters.formatEur(abs(proj))}"
            LocalInsightSlide(
                "Tempas",
                txt,
                "Dabartinis išlaidų tempas apie ${Formatters.formatEur(dailyPace)} per dieną, prognozuojamas mėnesio likutis $sign${Formatters.formatEur(abs(proj))}."
            )
        }
        budget.spent > 0.0 -> {
            val txt = "Tempas ~${Formatters.formatEur(dailyPace)}/d. · išleista ${Formatters.formatEur(budget.spent)}"
            LocalInsightSlide("Tempas", txt, txt)
        }
        else -> {
            val txt = "Šio mėnesio išlaidų tempas atsiras įvedus pirmą pirkinį"
            LocalInsightSlide("Tempas", txt, txt)
        }
    }

    // 4. Pastebėtas kainų pokytis arba brangiausias mėnesio pirkinys
    val priceChangeInsight = findNotablePriceChange(allReceipts, periodStart, periodEnd)
    val slide4 = if (priceChangeInsight != null) {
        LocalInsightSlide("Kainos", priceChangeInsight, priceChangeInsight)
    } else {
        val priciestItem = periodReceipts
            .flatMap { rwi -> rwi.items.map { rwi.receipt.storeName to it } }
            .maxByOrNull { (_, item) -> item.price }
        val priciestReceipt = periodReceipts.maxByOrNull { it.receipt.totalAmount }
        when {
            priciestItem != null && priciestItem.second.price > 0.0 -> {
                val (store, item) = priciestItem
                val label = item.specificName?.takeIf { it.isNotBlank() } ?: item.name
                val txt = "Brangiausias pirkinys: $label – ${Formatters.formatEur(item.price)} ($store)"
                LocalInsightSlide("Pirkinys", txt, txt)
            }
            priciestReceipt != null -> {
                val txt = "Didžiausias čekis: ${priciestReceipt.receipt.storeName} – ${Formatters.formatEur(priciestReceipt.receipt.totalAmount)}"
                LocalInsightSlide("Pirkinys", txt, txt)
            }
            else -> {
                val txt = "Palieskite – paklauskite DI asistento apie savo išlaidas"
                LocalInsightSlide("Asistentas", txt, txt)
            }
        }
    }

    return listOf(slide1, slide2, slide3, slide4)
}

private fun findNotablePriceChange(
    allReceipts: List<ReceiptWithItems>,
    periodStart: LocalDate,
    periodEnd: LocalDate
): String? {
    data class PricePoint(val date: LocalDate, val unitPrice: Double, val displayName: String)

    val byProduct = mutableMapOf<String, MutableList<PricePoint>>()
    allReceipts.forEach { rwi ->
        if (rwi.receipt.isWithoutReceipt) return@forEach
        val date = runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrNull() ?: return@forEach
        rwi.items.forEach { item ->
            val name = item.specificName?.trim()?.takeIf { it.length >= 3 }
                ?: item.genericName?.trim()?.takeIf { it.length >= 3 }
                ?: return@forEach
            val unitPrice = item.normalizedPrice?.takeIf { it > 0.0 }
                ?: (if (item.quantity > 0.0) item.price / item.quantity else item.price)
            if (unitPrice <= 0.0) return@forEach
            val key = name.lowercase(Locale.ROOT)
            byProduct.getOrPut(key) { mutableListOf() }.add(PricePoint(date, unitPrice, name))
        }
    }

    var bestChangePct = 0.0
    var bestText: String? = null
    byProduct.values.forEach { pts ->
        if (pts.size < 2) return@forEach
        val sorted = pts.sortedBy { it.date }
        val latest = sorted.last()
        if (latest.date.isBefore(periodStart) || latest.date.isAfter(periodEnd)) return@forEach
        val older = sorted.dropLast(1).lastOrNull { it.date.isBefore(latest.date) } ?: return@forEach
        if (older.unitPrice <= 0.0) return@forEach
        val pct = ((latest.unitPrice - older.unitPrice) / older.unitPrice) * 100.0
        if (abs(pct) >= 5.0 && abs(pct) <= 250.0 && abs(pct) > abs(bestChangePct)) {
            bestChangePct = pct
            val rounded = abs(pct).roundToInt()
            bestText = if (pct > 0.0) {
                "Kainos pokytis: „${latest.displayName}“ pabrango +$rounded %"
            } else {
                "Kainos pokytis: „${latest.displayName}“ atpigo -$rounded %"
            }
        }
    }
    return bestText
}

/**
 * Sukuria glaustą, tikslų realių mėnesio duomenų kontekstą Gemini finansų asistentui.
 */
internal fun buildMonthlyFinancialContext(
    allReceipts: List<ReceiptWithItems>,
    budget: BudgetSummary,
    periodStart: LocalDate,
    periodEnd: LocalDate
): String {
    val periodReceipts = allReceipts.filter { rwi ->
        val d = runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrNull()
        d != null && !d.isBefore(periodStart) && !d.isAfter(periodEnd)
    }
    val prevStart = periodStart.minusMonths(1)
    val prevEnd = periodEnd.minusMonths(1)
    val prevReceipts = allReceipts.filter { rwi ->
        val d = runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrNull()
        d != null && !d.isBefore(prevStart) && !d.isAfter(prevEnd)
    }

    val byStore = periodReceipts
        .groupBy { it.receipt.storeName.trim().ifBlank { "Kita" } }
        .mapValues { (_, list) -> list.sumOf { it.receipt.totalAmount } to list.size }
        .entries.sortedByDescending { it.value.first }

    val byCat = mutableMapOf<String, Double>()
    periodReceipts.forEach { rwi ->
        if (rwi.items.isNotEmpty()) {
            rwi.items.forEach { item ->
                val cat = CategoryCatalog.normalizeCategory(item.category)
                byCat[cat] = (byCat[cat] ?: 0.0) + item.price
            }
        } else {
            val cat = rwi.resolvePrimaryCategory()
            byCat[cat] = (byCat[cat] ?: 0.0) + rwi.receipt.totalAmount
        }
    }

    val prevByCat = mutableMapOf<String, Double>()
    prevReceipts.forEach { rwi ->
        if (rwi.items.isNotEmpty()) {
            rwi.items.forEach { item ->
                val cat = CategoryCatalog.normalizeCategory(item.category)
                prevByCat[cat] = (prevByCat[cat] ?: 0.0) + item.price
            }
        } else {
            val cat = rwi.resolvePrimaryCategory()
            prevByCat[cat] = (prevByCat[cat] ?: 0.0) + rwi.receipt.totalAmount
        }
    }

    val totalDiscounts = periodReceipts.sumOf { rwi ->
        rwi.receipt.discountSaved.coerceAtLeast(0.0) + rwi.receipt.loyaltyUsed.coerceAtLeast(0.0)
    }

    val topItems = periodReceipts
        .flatMap { rwi -> rwi.items.map { rwi.receipt.storeName to it } }
        .sortedByDescending { it.second.price }
        .take(12)

    return buildString {
        appendLine("Laikotarpis: $periodStart – $periodEnd")
        appendLine("Pajamos šį laikotarpį: ${Formatters.formatEur(budget.incomeInPeriod)}")
        appendLine("Turimas biudžetas (su likučiu): ${Formatters.formatEur(budget.available)}")
        appendLine("Išleista šį laikotarpį: ${Formatters.formatEur(budget.spent)} (${periodReceipts.size} įrašų)")
        appendLine("Likutis: ${Formatters.formatEur(budget.remaining)} (liko ${budget.daysLeft} d., ~${Formatters.formatEur(budget.perDay)}/d.)")
        budget.projectedEndBalance?.let {
            appendLine("Prognozuojamas mėnesio pabaigos likutis: ${Formatters.formatEur(it)}")
        }
        appendLine("Praėjusio laikotarpio išlaidos ($prevStart – $prevEnd): ${Formatters.formatEur(prevReceipts.sumOf { it.receipt.totalAmount })}")
        appendLine("Sutaupyta nuolaidomis ir lojalumu: ${Formatters.formatEur(totalDiscounts)}")
        appendLine()
        appendLine("Kategorijos (šis laikotarpis vs praėjęs):")
        byCat.entries.sortedByDescending { it.value }.forEach { (cat, amt) ->
            val prevAmt = prevByCat[cat] ?: 0.0
            appendLine("- $cat: ${Formatters.formatEur(amt)} (praėjusį mėn. ${Formatters.formatEur(prevAmt)})")
        }
        appendLine()
        appendLine("Parduotuvės šį laikotarpį:")
        byStore.take(15).forEach { (store, pair) ->
            appendLine("- $store: ${Formatters.formatEur(pair.first)} (${pair.second} kart.)")
        }
        if (topItems.isNotEmpty()) {
            appendLine()
            appendLine("Brangiausios prekės šį laikotarpį:")
            topItems.forEach { (store, item) ->
                val name = item.specificName?.takeIf { it.isNotBlank() } ?: item.name
                appendLine("- $name ($store): ${Formatters.formatEur(item.price)}")
            }
        }
    }
}

/**
 * 1A) Horizontaliai braukiama DI įžvalgų juosta pagrindiniame ekrane:
 * - Pilno pločio tekstas be suspaustų garso ikonų (dešinėje tik subtili „>“ rodyklė).
 * - 4 lokaliai iš Room DB skaičiuojamos įžvalgos (`HorizontalPager`, 0 API tokenų).
 * - 4 subtilūs taškeliai po kapsule (aktyvus – šampaninio aukso).
 */
@Composable
internal fun SwipeableAiInsightBar(
    slides: List<LocalInsightSlide>,
    onOpenAssistant: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gold = ForestColors.ChampagneGold
    val safeSlides = remember(slides) {
        if (slides.isEmpty()) {
            listOf(
                LocalInsightSlide(
                    badge = "DI",
                    headline = "Palieskite – paklauskite DI finansų asistento",
                    spokenText = "Palieskite – paklauskite DI finansų asistento"
                )
            )
        } else {
            slides
        }
    }
    val pagerState = rememberPagerState(pageCount = { safeSlides.size })

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpenAssistant,
            cornerRadius = 50.dp,
            goldAccentBorder = true,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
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
                Spacer(modifier = Modifier.width(10.dp))
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) { page ->
                    val slide = safeSlides[page]
                    Text(
                        text = slide.headline,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                            lineHeight = 16.sp
                        ),
                        fontWeight = FontWeight.Medium,
                        color = ForestColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Atidaryti DI finansų asistentą",
                    tint = gold.copy(alpha = 0.80f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (safeSlides.size > 1) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(safeSlides.size) { idx ->
                    val active = pagerState.currentPage == idx
                    val dotColor by animateColorAsState(
                        targetValue = if (active) gold else Color.White.copy(alpha = 0.22f),
                        label = "insightDotColor_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .size(width = if (active) 16.dp else 5.dp, height = 4.5.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}

/**
 * 1B) Tamsaus skysto stiklo (`#08120E`, 1.dp auksinis/smaragdinis rėmelis)
 * iššokantis DI finansų asistento langas (`ModalBottomSheet`) su:
 * - išsamia mėnesio santrauka,
 * - pokalbio sritimi per esamą Gemini API,
 * - Android `SpeechRecognizer` (`lt-LT`) mikrofono mygtuku,
 * - Android `TextToSpeech` (`lt-LT`) įgarsinimo mygtuku su saugiu fallback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AiFinanceAssistantSheet(
    allReceipts: List<ReceiptWithItems>,
    budget: BudgetSummary,
    periodStart: LocalDate,
    periodEnd: LocalDate,
    monthLabel: String,
    slides: List<LocalInsightSlide>,
    onAskGemini: suspend (question: String, financialContext: String, history: List<Pair<Boolean, String>>) -> Result<String>,
    onDictateExpenseToDialog: (note: String, amount: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    val gold = ForestColors.ChampagneGold
    val emerald = ForestColors.Emerald
    val mint = ForestColors.Mint

    val financialContext = remember(allReceipts, budget, periodStart, periodEnd) {
        buildMonthlyFinancialContext(allReceipts, budget, periodStart, periodEnd)
    }

    val topStoreName = remember(allReceipts, periodStart, periodEnd) {
        allReceipts
            .filter { rwi ->
                val d = runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrNull()
                d != null && !d.isBefore(periodStart) && !d.isAfter(periodEnd)
            }
            .groupBy { it.receipt.storeName.trim() }
            .maxByOrNull { (_, list) -> list.sumOf { it.receipt.totalAmount } }
            ?.key
            ?.takeIf { it.isNotBlank() }
    }

    val quickPrompts = remember(topStoreName) {
        listOf(
            if (topStoreName != null) "Kiek šį mėnesį išleidau $topStoreName?" else "Kiek šį mėnesį išleidau?",
            "Kur labiausiai išaugo išlaidos?",
            "Kaip sutaupyti iki mėnesio galo?",
            "Kiek sutaupiau nuolaidomis?"
        )
    }

    val monthlySummarySpeech = remember(slides, budget, monthLabel) {
        val parts = mutableListOf("$monthLabel finansų santrauka.")
        parts.add("Išleista ${Formatters.formatEur(budget.spent)}.")
        if (budget.hasAnyIncome) {
            parts.add("Likutis ${Formatters.formatEur(budget.remaining)}.")
        }
        slides.take(3).forEach { parts.add(it.spokenText) }
        parts.joinToString(" ")
    }

    val messages = remember { mutableStateListOf<AssistantChatMessage>() }
    var inputText by remember { mutableStateOf("") }
    var isThinking by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf<String?>(null) }
    var isListening by remember { mutableStateOf(false) }
    var speakingMessageKey by remember { mutableStateOf<String?>(null) }
    var ttsStatusNote by remember { mutableStateOf<String?>(null) }

    // --- Android TextToSpeech (lt-LT su saugiu fallback) ---
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsLtAvailable by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        var localTts: TextToSpeech? = null
        localTts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = localTts ?: return@TextToSpeech
                val ltLocale = Locale.forLanguageTag("lt-LT")
                val ltRes = runCatching { engine.setLanguage(ltLocale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                if (ltRes != TextToSpeech.LANG_MISSING_DATA && ltRes != TextToSpeech.LANG_NOT_SUPPORTED) {
                    ttsLtAvailable = true
                    ttsReady = true
                } else {
                    val fallbackRes = runCatching { engine.setLanguage(Locale.getDefault()) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                    ttsLtAvailable = false
                    ttsReady = fallbackRes != TextToSpeech.LANG_MISSING_DATA && fallbackRes != TextToSpeech.LANG_NOT_SUPPORTED
                }
                engine.setSpeechRate(0.98f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        speakingMessageKey = null
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        speakingMessageKey = null
                    }
                })
            } else {
                ttsReady = false
            }
        }
        ttsEngine = localTts
        onDispose {
            runCatching {
                localTts?.stop()
                localTts?.shutdown()
            }
            ttsEngine = null
            speakingMessageKey = null
        }
    }

    fun toggleSpeak(key: String, text: String) {
        val engine = ttsEngine
        if (speakingMessageKey == key) {
            runCatching { engine?.stop() }
            speakingMessageKey = null
            return
        }
        if (engine == null || !ttsReady) {
            ttsStatusNote = "Įrenginyje nepasiekiamas balso įgarsinimo (TTS) variklis."
            return
        }
        ttsStatusNote = if (!ttsLtAvailable) {
            "Lietuviškas balso paketas neįdiegtas – skaitoma numatytuoju įrenginio balsu."
        } else {
            null
        }
        val cleanText = text
            .replace("*", "")
            .replace("•", ",")
            .replace("€", " eurų")
        speakingMessageKey = key
        runCatching {
            engine.stop()
            engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, key)
        }.onFailure {
            speakingMessageKey = null
            ttsStatusNote = "Nepavyko paleisti įgarsinimo."
        }
    }

    // --- Android SpeechRecognizer (lt-LT, nemokamas) + fallback į RecognizerIntent ---
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    val fallbackVoiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListening = false
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                inputText = spoken
                voiceStatus = null
            }
        }
    }

    fun startSpeechRecognitionInternal() {
        val recognizerAvailable = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
        if (!recognizerAvailable) {
            val fallbackIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "lt-LT")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Klauskite apie finansus arba pasakykite išlaidą")
            }
            val ok = runCatching { fallbackVoiceLauncher.launch(fallbackIntent) }.isSuccess
            if (!ok) {
                voiceStatus = "Šiame įrenginyje balso atpažinimas nepasiekiamas."
            }
            return
        }

        runCatching { speechRecognizer?.destroy() }
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                voiceStatus = "Klausausi lietuviškai… kalbėkite dabar"
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                voiceStatus = "Atpažįstama…"
            }
            override fun onError(error: Int) {
                isListening = false
                voiceStatus = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Balso neišgirdau – pabandykite dar kartą."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Kalbėjimo laikas baigėsi."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Reikalingas mikrofono leidimas."
                    else -> "Nepavyko atpažinti balso (kodas $error)."
                }
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!spoken.isNullOrBlank()) {
                    inputText = spoken
                    voiceStatus = null
                } else {
                    voiceStatus = "Balso neišgirdau – pabandykite dar kartą."
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!partial.isNullOrBlank()) {
                    inputText = partial
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "lt-LT")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "lt-LT")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching {
            sr.startListening(intent)
        }.onFailure {
            isListening = false
            voiceStatus = "Nepavyko paleisti mikrofono."
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSpeechRecognitionInternal()
        } else {
            voiceStatus = "Mikrofono leidimas nesuteiktas – klausimą galite įvesti tekstu."
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
        }
    }

    fun toggleMicrophone() {
        if (isListening) {
            runCatching { speechRecognizer?.stopListening() }
            isListening = false
            voiceStatus = null
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startSpeechRecognitionInternal()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun submitQuestion(rawQuestion: String) {
        val q = rawQuestion.trim()
        if (q.isBlank() || isThinking) return
        voiceStatus = null
        inputText = ""
        val historySnapshot = messages
            .filter { !it.isError }
            .map { it.isUser to it.text }
        messages.add(AssistantChatMessage(id = System.nanoTime(), isUser = true, text = q))
        isThinking = true
        coroutineScope.launch {
            val result = onAskGemini(q, financialContext, historySnapshot)
            isThinking = false
            result.fold(
                onSuccess = { answer ->
                    messages.add(AssistantChatMessage(id = System.nanoTime(), isUser = false, text = answer))
                },
                onFailure = { err ->
                    messages.add(
                        AssistantChatMessage(
                            id = System.nanoTime(),
                            isUser = false,
                            text = err.message ?: "Nepavyko gauti DI atsakymo.",
                            isError = true
                        )
                    )
                }
            )
        }
    }

    LaunchedEffect(messages.size, isThinking) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val detectedSpokenExpense = remember(inputText) {
        val trimmed = inputText.trim()
        if (trimmed.isNotBlank() && Regex("""\d+(?:[.,]\d{1,2})?""").containsMatchIn(trimmed) && !trimmed.contains("?")) {
            val (note, amt) = parseDictatedExpenseQuick(trimmed)
            if (amt.isNotBlank() && note.isNotBlank()) note to amt else null
        } else {
            null
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "micPulse")
    val micScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micScale"
    )

    val isDark = ForestColors.IsDark
    val sheetBg = if (isDark) Color(0xFF06110C) else ForestColors.Background
    val panelGradient = if (isDark) {
        listOf(Color(0xFF0A1712), Color(0xFF06100C))
    } else {
        listOf(Color(0xFFFFFFFF), Color(0xFFF3F8F5))
    }
    val innerCardBg = if (isDark) Color(0xFF0A1913).copy(alpha = 0.85f) else Color(0xFFF2F7F4)
    val chipBg = if (isDark) Color.White.copy(alpha = 0.06f) else Color(0xFFEBF3EE)
    val aiBubbleBg = if (isDark) Color(0xFF0E2119) else Color(0xFFEAF3EE)
    val pillIdleBg = if (isDark) Color(0xFF0A1712) else Color(0xFFFFFFFF)
    val inputBg = if (isDark) Color(0xFF0A1913) else Color(0xFFF2F7F4)
    val primaryText = if (isDark) Color.White else ForestColors.TextPrimary
    val subtleStroke = if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.14f)
    val errorTextColor = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        scrimColor = Color.Black.copy(alpha = if (isDark) 0.68f else 0.45f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 42.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(gold.copy(alpha = 0.50f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            gold.copy(alpha = 0.45f),
                            emerald.copy(alpha = 0.35f),
                            if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
                        )
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(panelGradient))
                .navigationBarsPadding()
                .imePadding()
                .padding(16.dp)
        ) {
            // Viršutinė antraštė
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = gold,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "DI finansų asistentas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                        Text(
                            text = "$monthLabel · Gemini",
                            style = MaterialTheme.typography.labelSmall,
                            color = ForestColors.TextSecondary
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f))
                        .pressScaleClickable(pressedScale = 0.90f, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Uždaryti",
                        tint = ForestColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Išsami mėnesio santrauka + „Klausytis“ mygtukas
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(innerCardBg)
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            listOf(gold.copy(alpha = 0.35f), emerald.copy(alpha = 0.25f))
                        ),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mėnesio santrauka",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = gold
                    )
                    val summarySpeaking = speakingMessageKey == "monthly_summary"
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (summarySpeaking) emerald.copy(alpha = 0.22f) else pillIdleBg
                            )
                            .border(
                                1.dp,
                                if (summarySpeaking) mint.copy(alpha = 0.6f) else gold.copy(alpha = 0.4f),
                                CircleShape
                            )
                            .pressScaleClickable(pressedScale = 0.94f) {
                                toggleSpeak("monthly_summary", monthlySummarySpeech)
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (summarySpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Klausytis santraukos",
                            tint = if (summarySpeaking) mint else gold,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (summarySpeaking) "Sustabdyti" else "Klausytis",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (summarySpeaking) mint else gold
                        )
                    }
                }

                slides.forEach { slide ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "•",
                            color = mint,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = slide.headline,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = ForestColors.TextPrimary
                        )
                    }
                }
            }

            if (ttsStatusNote != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = ttsStatusNote!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = gold.copy(alpha = 0.85f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Greitieji klausimų pavyzdžiai
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPrompts.forEach { prompt ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(chipBg)
                            .border(1.dp, emerald.copy(alpha = 0.30f), CircleShape)
                            .pressScaleClickable(pressedScale = 0.95f) { submitQuestion(prompt) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelSmall,
                            color = ForestColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Pokalbio sritis
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 270.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                if (messages.isEmpty() && !isThinking) {
                    item(key = "empty_hint") {
                        Text(
                            text = "Klauskite bet ko apie šio mėnesio išlaidas, parduotuves ar taupymą – arba paspauskite mikrofoną ir pasakykite klausimą (arba išlaidą, pvz. „Kava 4,50 €“).",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextSecondary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    val msgKey = "msg_${msg.id}"
                    val isSpeakingThis = speakingMessageKey == msgKey
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 18.dp,
                                        topEnd = 18.dp,
                                        bottomStart = if (msg.isUser) 18.dp else 6.dp,
                                        bottomEnd = if (msg.isUser) 6.dp else 18.dp
                                    )
                                )
                                .background(
                                    when {
                                        msg.isUser -> emerald.copy(alpha = if (isDark) 0.22f else 0.14f)
                                        msg.isError -> Color(0xFFEF4444).copy(alpha = 0.14f)
                                        else -> aiBubbleBg
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        msg.isUser -> mint.copy(alpha = 0.45f)
                                        msg.isError -> Color(0xFFEF4444).copy(alpha = 0.45f)
                                        else -> gold.copy(alpha = 0.28f)
                                    },
                                    shape = RoundedCornerShape(
                                        topStart = 18.dp,
                                        topEnd = 18.dp,
                                        bottomStart = if (msg.isUser) 18.dp else 6.dp,
                                        bottomEnd = if (msg.isUser) 6.dp else 18.dp
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                color = if (msg.isError) errorTextColor else primaryText
                            )
                            if (!msg.isUser && !msg.isError) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (isSpeakingThis) emerald.copy(alpha = 0.22f) else pillIdleBg
                                        )
                                        .border(
                                            1.dp,
                                            if (isSpeakingThis) mint.copy(alpha = 0.55f) else gold.copy(alpha = 0.36f),
                                            CircleShape
                                        )
                                        .pressScaleClickable(pressedScale = 0.94f) {
                                            toggleSpeak(msgKey, msg.text)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSpeakingThis) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Klausytis atsakymo",
                                        tint = if (isSpeakingThis) mint else gold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (isSpeakingThis) "Sustabdyti" else "Klausytis",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSpeakingThis) mint else gold
                                    )
                                }
                            }
                        }
                    }
                }

                if (isThinking) {
                    item(key = "thinking_row") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = gold
                            )
                            Text(
                                text = "Gemini analizuoja jūsų duomenis…",
                                style = MaterialTheme.typography.bodySmall,
                                color = gold
                            )
                        }
                    }
                }
            }

            // Jei vartotojas padiktavo išlaidą su suma (pvz. „Kava 4,50 €“), pasiūlome greitą įrašymą be čekio
            if (detectedSpokenExpense != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(emerald.copy(alpha = 0.18f))
                        .border(1.dp, mint.copy(alpha = 0.50f), CircleShape)
                        .pressScaleClickable(pressedScale = 0.96f) {
                            onDictateExpenseToDialog(detectedSpokenExpense.first, detectedSpokenExpense.second)
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddCircleOutline,
                        contentDescription = null,
                        tint = mint,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Įrašyti kaip išlaidą be čekio: „${detectedSpokenExpense.first}“ (${detectedSpokenExpense.second} €)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = mint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (voiceStatus != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = voiceStatus!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isListening) mint else gold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Apatiniai valdikliai su aiškiu tarpu spacedBy(12.dp): įvestis + didelis Mikrofonas + Siųsti
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = "Klauskite apie išlaidas…",
                            color = ForestColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitQuestion(inputText) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = primaryText,
                        unfocusedTextColor = primaryText,
                        focusedBorderColor = mint.copy(alpha = 0.70f),
                        unfocusedBorderColor = subtleStroke,
                        focusedContainerColor = inputBg,
                        unfocusedContainerColor = inputBg,
                        cursorColor = gold
                    ),
                    modifier = Modifier.weight(1f)
                )

                // Didelis, patogus Mikrofono mygtukas (Android SpeechRecognizer lt-LT)
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .scale(if (isListening) micScale else 1f)
                        .clip(CircleShape)
                        .background(
                            if (isListening) {
                                Brush.radialGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C)))
                            } else if (isDark) {
                                Brush.radialGradient(listOf(Color(0xFF0F241C), Color(0xFF06110C)))
                            } else {
                                Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE7F2EC)))
                            }
                        )
                        .border(
                            width = 1.2.dp,
                            color = if (isListening) Color(0xFFFCA5A5) else gold.copy(alpha = 0.65f),
                            shape = CircleShape
                        )
                        .pressScaleClickable(pressedScale = 0.92f, strongHaptic = true, onClick = ::toggleMicrophone),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = if (isListening) "Sustabdyti klausymą" else "Kalbėti lietuviškai",
                        tint = if (isListening) Color.White else gold,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Siųsti klausimą į Gemini API
                val canSend = inputText.isNotBlank() && !isThinking
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) {
                                Brush.horizontalGradient(listOf(Color(0xFF2ED188), Color(0xFF059669)))
                            } else if (isDark) {
                                Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.05f)))
                            } else {
                                Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.06f), Color.Black.copy(alpha = 0.04f)))
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (canSend) Color.White.copy(alpha = 0.45f) else subtleStroke,
                            shape = CircleShape
                        )
                        .pressScaleClickable(pressedScale = 0.92f) {
                            if (canSend) submitQuestion(inputText)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Siųsti klausimą",
                        tint = if (canSend) Color.White else ForestColors.TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

private fun parseDictatedExpenseQuick(spoken: String): Pair<String, String> {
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
