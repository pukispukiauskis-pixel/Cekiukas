package lt.cekiukas.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lt.cekiukas.app.ui.PurchaseRhythmEntry
import lt.cekiukas.app.ui.ShelfInflationInsight
import lt.cekiukas.app.ui.StoreDuelEntry
import lt.cekiukas.app.ui.components.AutoResizeAmountText
import lt.cekiukas.app.ui.components.ForestCard
import lt.cekiukas.app.ui.components.StoreLogoAvatar
import lt.cekiukas.app.ui.theme.ForestColors
import java.util.Locale

// ---------- 1) Kortelė „Mano infliacija“ (Asmeninio krepšelio indeksas) ----------

@Composable
fun ShelfInflationCard(
    insight: ShelfInflationInsight,
    modifier: Modifier = Modifier
) {
    ForestCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ForestColors.Amber.copy(alpha = 0.16f),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                        contentDescription = null,
                        tint = ForestColors.Amber,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = "Mano infliacija",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ForestColors.TextPrimary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (!insight.hasEnoughData) {
            Text(
                text = "Sukaupus daugiau pasikartojančių pirkinių, čia matysi savo krepšelio infliaciją.",
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.TextSecondary
            )
        } else {
            val isRising = insight.changePercent > 0.05
            val isFalling = insight.changePercent < -0.05
            val accentColor = when {
                isRising -> ForestColors.Coral
                isFalling -> ForestColors.Mint
                else -> ForestColors.Amber
            }
            val sign = if (insight.changePercent > 0.0) "+" else ""
            val formattedPct = "$sign${String.format(Locale.forLanguageTag("lt-LT"), "%.1f", insight.changePercent)} %"

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AutoResizeAmountText(
                        text = formattedPct,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        minFontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Tavo ${insight.productCount} dažniausių prekių krepšelis per 3 mėn.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                InflationMiniSparkline(
                    values = insight.sparklineValues,
                    lineColor = accentColor,
                    modifier = Modifier
                        .width(116.dp)
                        .height(50.dp)
                )
            }
        }
    }
}

@Composable
private fun InflationMiniSparkline(
    values: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val fillBrush = remember(lineColor) {
        Brush.verticalGradient(
            colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f))
        )
    }

    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minVal = values.min()
        val maxVal = values.max()
        val span = (maxVal - minVal).takeIf { it > 0.001 } ?: 1.0
        val padY = 4.dp.toPx()
        val usableH = (size.height - padY * 2).coerceAtLeast(1f)
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)

        val points = values.mapIndexed { idx, v ->
            val x = idx * stepX
            val normalizedY = ((v - minVal) / span).toFloat()
            val y = size.height - padY - normalizedY * usableH
            Offset(x, y)
        }

        val strokePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) / 2f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(strokePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }

        drawPath(path = fillPath, brush = fillBrush)
        drawPath(
            path = strokePath,
            color = lineColor,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(
            color = lineColor,
            radius = 3.dp.toPx(),
            center = points.last()
        )
    }
}

// ---------- 2) Kortelė „Kur pigiausia“ (Parduotuvių dvikova) ----------

@Composable
fun ShelfCheapestStoreCard(
    duels: List<StoreDuelEntry>,
    modifier: Modifier = Modifier
) {
    var expandedStoreName by rememberSaveable { mutableStateOf<String?>(null) }

    ForestCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ForestColors.Mint.copy(alpha = 0.16f),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.ShoppingBag,
                        contentDescription = null,
                        tint = ForestColors.Mint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column {
                Text(
                    text = "Kur pigiausia",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ForestColors.TextPrimary
                )
                Text(
                    text = "Parduotuvių palyginimas pagal tas pačias prekes",
                    style = MaterialTheme.typography.labelSmall,
                    color = ForestColors.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (duels.isEmpty()) {
            Text(
                text = "Nusipirkus tų pačių prekių bent 2 skirtingose parduotuvėse, čia pamatysi, kur jos pigiausios.",
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.TextSecondary
            )
        } else {
            duels.forEachIndexed { idx, duel ->
                val isExpanded = expandedStoreName == duel.storeName
                val arrowRotation by animateFloatAsState(
                    targetValue = if (isExpanded) 90f else 0f,
                    label = "storeDuelArrow"
                )

                if (idx > 0) {
                    HorizontalDivider(color = ForestColors.CardBorder)
                }

                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                expandedStoreName = if (isExpanded) null else duel.storeName
                            }
                            .padding(vertical = 10.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StoreLogoAvatar(
                            storeName = duel.storeName,
                            size = 30.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = duel.storeName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ForestColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ForestColors.Mint.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = formatCheapestBadgeLt(duel.winsCount),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ForestColors.Mint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = if (isExpanded) "Suskleisti" else "Išskleisti",
                            tint = if (isExpanded) ForestColors.Mint else ForestColors.TextSecondary,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer { rotationZ = arrowRotation }
                        )
                    }

                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 6.dp, end = 6.dp, bottom = 10.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ForestColors.Background)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            duel.winningProducts.forEach { prod ->
                                val bestPriceStr = formatUnitPriceInsight(prod.bestUnitPrice, prod.unitLabel)
                                val runnerUpText = if (prod.runnerUpStore != null && prod.runnerUpUnitPrice != null) {
                                    " · ${prod.runnerUpStore}: ${formatUnitPriceInsight(prod.runnerUpUnitPrice, prod.unitLabel)}"
                                } else {
                                    ""
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = prod.productName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ForestColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "$bestPriceStr$runnerUpText",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ForestColors.Mint,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- 3) Kortelė „Pirkimo ritmas“ (Laikas pirkti) ----------

@Composable
fun ShelfPurchaseRhythmCard(
    rhythms: List<PurchaseRhythmEntry>,
    onAddToShoppingList: (productName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    val visibleItems = remember(rhythms, showAll) {
        if (showAll) rhythms else rhythms.take(5)
    }

    ForestCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ForestColors.Amber.copy(alpha = 0.16f),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = ForestColors.Amber,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column {
                Text(
                    text = "Pirkimo ritmas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ForestColors.TextPrimary
                )
                Text(
                    text = "Reguliariai perkamos prekės pagal tavo tempą",
                    style = MaterialTheme.typography.labelSmall,
                    color = ForestColors.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (rhythms.isEmpty()) {
            Text(
                text = "Nusipirkus tą pačią prekę bent 3 skirtingomis dienomis, čia matysi jos pirkimo ritmą ir priminimą, kada laikas pirkti.",
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.TextSecondary
            )
        } else {
            visibleItems.forEachIndexed { idx, entry ->
                if (idx > 0) {
                    HorizontalDivider(color = ForestColors.CardBorder)
                }
                val accent = if (entry.isTimeToBuy) ForestColors.Amber else ForestColors.Mint
                val statusText = if (entry.isTimeToBuy) {
                    "Perkama kas ~${entry.avgIntervalDays} d. · Laikas pirkti"
                } else {
                    "Perkama kas ~${entry.avgIntervalDays} d. · Dar ~${entry.daysRemaining} d."
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.productName,
                            style = MaterialTheme.typography.titleSmall,
                            color = ForestColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (entry.isTimeToBuy) FontWeight.SemiBold else FontWeight.Normal,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = { onAddToShoppingList(entry.productName) },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ForestColors.Mint.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Pridėti į pirkinių sąrašą",
                            tint = ForestColors.Mint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (rhythms.size > 5) {
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = { showAll = !showAll },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = if (showAll) "Suskleisti" else "Rodyti daugiau (${rhythms.size - 5})",
                        color = ForestColors.Mint,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private fun formatCheapestBadgeLt(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val noun = when {
        mod100 in 11..19 -> "prekių"
        mod10 == 1 -> "prekei"
        else -> "prekėms"
    }
    return "Pigiausia $count $noun"
}

private fun formatUnitPriceInsight(value: Double, unitLabel: String): String {
    val num = String.format(Locale.forLanguageTag("lt-LT"), "%.2f", value)
    return "$num $unitLabel"
}
