package lt.cekiukas.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fireplace
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import lt.cekiukas.app.data.model.CategoryCatalog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings

// ---------- Smaragdinis Aurora fonas ir stiklinė kortelė ----------

private val CardShape = RoundedCornerShape(16.dp)

/**
 * Gilus tamsus miško/obsidiano fonas (#060D0A) su švelniu smaragdiniu Aurora švytėjimu.
 * Šviesioje temoje naudoja švarų švelniai žalsvą foną.
 */
@Composable
fun EmeraldAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = ForestColors.Background
    val emerald = ForestColors.Emerald
    val isDark = ForestColors.IsDark

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (isDark) {
                // Viršutinis kairysis smaragdinis švytėjimas
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            emerald.copy(alpha = 0.22f),
                            emerald.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.20f, size.height * 0.08f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.20f, size.height * 0.08f)
                )
                // Vidurinis dešinysis gilus miško švytėjimas
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF059669).copy(alpha = 0.16f),
                            emerald.copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.90f, size.height * 0.42f),
                        radius = size.width * 0.78f
                    ),
                    radius = size.width * 0.78f,
                    center = Offset(size.width * 0.90f, size.height * 0.42f)
                )
                // Apatinis subtilus švytėjimas po plūduriuojančia navigacijos juosta
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            emerald.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.50f, size.height * 0.96f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.50f, size.height * 0.96f)
                )
            } else {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            emerald.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.2f, size.height * 0.06f),
                        radius = size.width * 0.8f
                    ),
                    radius = size.width * 0.8f,
                    center = Offset(size.width * 0.2f, size.height * 0.06f)
                )
            }
        }
        content()
    }
}

/**
 * Minimalistinė švytinti „Čekiuko“ emblema (lapelis-čekis) tamsaus smaragdo fone.
 */
@Composable
fun CekiukasEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 34.dp
) {
    val emerald = ForestColors.Emerald
    val mint = ForestColors.Mint
    val isDark = ForestColors.IsDark
    val shape = RoundedCornerShape(11.dp)

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (isDark) 10.dp else 4.dp,
                shape = shape,
                ambientColor = emerald,
                spotColor = emerald
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        emerald.copy(alpha = if (isDark) 0.34f else 0.22f),
                        Color(0xFF064E3B).copy(alpha = if (isDark) 0.78f else 0.15f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(mint.copy(alpha = 0.85f), emerald.copy(alpha = 0.35f))
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.58f)) {
            val w = this.size.width
            val h = this.size.height
            // Lapelis-čekis: švelni lapo / čekio kontūro forma su dantytu apačios kraštu
            val leafReceipt = Path().apply {
                moveTo(w * 0.20f, h * 0.10f)
                cubicTo(w * 0.58f, h * 0.04f, w * 0.88f, h * 0.24f, w * 0.84f, h * 0.62f)
                lineTo(w * 0.84f, h * 0.90f)
                lineTo(w * 0.68f, h * 0.80f)
                lineTo(w * 0.52f, h * 0.90f)
                lineTo(w * 0.36f, h * 0.80f)
                lineTo(w * 0.20f, h * 0.90f)
                close()
            }
            drawPath(
                path = leafReceipt,
                color = if (isDark) mint else Color(0xFF047857),
                style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
            )
            // 2 trumpos čekio eilutės viduje
            drawLine(
                color = if (isDark) Color(0xFFD1FAE5) else Color(0xFF047857),
                start = Offset(w * 0.34f, h * 0.38f),
                end = Offset(w * 0.66f, h * 0.38f),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = if (isDark) Color(0xFFA7F3D0) else Color(0xFF059669),
                start = Offset(w * 0.34f, h * 0.56f),
                end = Offset(w * 0.56f, h * 0.56f),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

/** Pusiau permatoma tamsaus smaragdo stiklo kortelė su plonu švytinčiu rėmeliu (#10B981). */
@Composable
fun ForestCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 16.dp,
    glowBorder: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val isDark = ForestColors.IsDark
    val emerald = ForestColors.Emerald
    val bgBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xD910221A),
                Color(0xCC0A1611)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFAFFFFFF),
                Color(0xF0F5FAF7)
            )
        )
    }
    val borderBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                emerald.copy(alpha = if (glowBorder) 0.58f else 0.36f),
                emerald.copy(alpha = if (glowBorder) 0.18f else 0.10f),
                emerald.copy(alpha = if (glowBorder) 0.38f else 0.22f)
            )
        } else {
            listOf(
                emerald.copy(alpha = if (glowBorder) 0.45f else 0.25f),
                emerald.copy(alpha = 0.12f)
            )
        }
    )

    val base = modifier
        .shadow(
            elevation = if (isDark) 8.dp else 3.dp,
            shape = shape,
            ambientColor = emerald.copy(alpha = if (isDark) 0.35f else 0.12f),
            spotColor = emerald.copy(alpha = if (isDark) 0.35f else 0.12f)
        )
        .clip(shape)
        .background(bgBrush)
        .border(1.dp, borderBrush, shape)
    val clickable = if (onClick != null) base.clickable(onClick = onClick) else base
    Column(modifier = clickable.padding(contentPadding), content = content)
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(top = 8.dp, bottom = 2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = ForestColors.TextPrimary
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = ForestColors.TextSecondary
            )
        }
    }
}

// ---------- Parduotuvės ženkliukas ----------

/**
 * Apvalus parduotuvės arba išlaidos be čekio avataras (38 dp) čekių sąrašui:
 * - Atpažinti tinklai (Norfa, Lidl, Iki, Maxima, Rimi, Aibė/Šilas/Express) gauna savo spalvą ir raidę.
 * - Kiti čekiai – pirmoji raidė neutraliame temos fone.
 * - Išlaidos be čekio – Material piktograma pagal pavadinimą arba kategoriją.
 */
@Composable
fun ReceiptStoreAvatar(
    storeName: String,
    primaryCategory: String,
    isWithoutReceipt: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    val lower = storeName.trim().lowercase()
    if (isWithoutReceipt) {
        val (icon, tint) = when {
            lower.contains("elektr") || lower.contains("ignit") || lower.contains("eso") || lower.contains("enefit") ->
                Icons.Default.Bolt to Color(0xFFEBB44B)
            lower.contains("vand") ->
                Icons.Default.WaterDrop to Color(0xFF42A5F5)
            lower.contains("duj") ->
                Icons.Default.LocalFireDepartment to Color(0xFFFF7043)
            lower.contains("malk") ->
                Icons.Default.Forest to Color(0xFF8D6E63)
            lower.contains("briket") || lower.contains("durp") || lower.contains("angli") || lower.contains("granul") ->
                Icons.Default.Fireplace to Color(0xFFE67E22)
            lower.contains("šild") || lower.contains("sild") || lower.contains("centrin") ->
                Icons.Default.Thermostat to Color(0xFFFF8A65)
            lower.contains("internet") || lower.contains("wi-fi") || lower.contains("wifi") || lower.contains(" tv") || lower.contains("/tv") || lower.contains("telia") || lower.contains("cgates") ->
                Icons.Default.Wifi to Color(0xFF26A69A)
            lower.contains("atliek") || lower.contains("šiukšl") || lower.contains("siuksl") || lower.contains("ekonovu") ->
                Icons.Default.DeleteOutline to Color(0xFF78909C)
            lower.contains("bendrij") || lower.contains("namas") || lower.contains("administ") || lower.contains("nuom") ->
                Icons.Default.Apartment to Color(0xFFA1887F)
            lower.contains("telefon") || lower.contains("tele2") || lower.contains("bitė") || lower.contains("bite") ->
                Icons.Default.Phone to Color(0xFF26A69A)
            lower.contains("kavin") || lower.contains("restoran") || lower.contains("kava") ->
                Icons.Default.LocalCafe to Color(0xFFAB47BC)
            else -> {
                val def = CategoryCatalog.definitionFor(primaryCategory)
                def.icon to def.color
            }
        }
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.20f))
                .border(1.dp, tint.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = storeName,
                tint = tint,
                modifier = Modifier.size(size * 0.52f)
            )
        }
        return
    }

    data class StoreStyle(
        val letter: String,
        val bg: Color,
        val fg: Color,
        val border: Color? = null
    )

    val style = when {
        lower.contains("norfa") -> StoreStyle("N", Color(0xFF2E9E5B), Color.White)
        lower.contains("lidl") -> StoreStyle("L", Color(0xFFFFD600), Color(0xFF0050AA), Color(0xFF0050AA))
        lower == "iki" || lower.startsWith("iki ") || lower.contains(" iki") || lower.contains("iki express") ->
            StoreStyle("I", Color(0xFF7CB342), Color.White)
        lower.contains("maxima") -> StoreStyle("M", Color(0xFFD32F2F), Color.White)
        lower.contains("rimi") -> StoreStyle("R", Color(0xFF9B1B30), Color.White)
        lower.contains("aibė") || lower.contains("aibe") ->
            StoreStyle("A", ForestColors.Mint.copy(alpha = 0.22f), ForestColors.Mint, ForestColors.Mint.copy(alpha = 0.45f))
        lower.contains("šilas") || lower.contains("silas") ->
            StoreStyle("Š", ForestColors.Mint.copy(alpha = 0.22f), ForestColors.Mint, ForestColors.Mint.copy(alpha = 0.45f))
        lower.contains("express") ->
            StoreStyle("E", ForestColors.Mint.copy(alpha = 0.22f), ForestColors.Mint, ForestColors.Mint.copy(alpha = 0.45f))
        else -> {
            val ch = storeName.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
            StoreStyle(ch, ForestColors.CardBorder, ForestColors.TextPrimary, ForestColors.TextSecondary.copy(alpha = 0.25f))
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(style.bg)
            .then(
                if (style.border != null) Modifier.border(1.5.dp, style.border, CircleShape) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = style.letter,
            color = style.fg,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * 0.44f).sp
        )
    }
}

/** Užapvalintas spalvotas kvadratas su pirmąja pavadinimo raide. */
@Composable
fun StoreBadge(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    color: Color = ForestColors.Coral,
    textColor: Color = ForestColors.OnAccent,
    overrideText: String? = null
) {
    val letter = overrideText
        ?: name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString()
        ?: "?"
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp
        )
    }
}

// ---------- Smėlio laikrodis ----------

/**
 * Stilizuotas smėlio laikrodis: baltas kontūras, gintarinis smėlis.
 * Viršutinėje dalyje – likusi biudžeto dalis, apatinėje – išleista.
 */
@Composable
fun Hourglass(remainingFraction: Float, modifier: Modifier = Modifier) {
    val sandTop = remainingFraction.coerceIn(0f, 1f)
    val sandBottom = 1f - sandTop
    val outline = ForestColors.TextPrimary
    val sand = ForestColors.Amber

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 2.4.dp.toPx()
        val capH = 5.dp.toPx()
        val capRadius = CornerRadius(capH / 2f, capH / 2f)

        val left = w * 0.14f
        val right = w * 0.86f
        val cx = w / 2f
        val neck = w * 0.07f
        val top = capH + stroke
        val bottom = h - capH - stroke
        val mid = (top + bottom) / 2f
        val bulbH = mid - top

        val glass = Path().apply {
            moveTo(left, top)
            cubicTo(left, top + bulbH * 0.55f, cx - neck, mid - bulbH * 0.28f, cx - neck, mid)
            cubicTo(cx - neck, mid + bulbH * 0.28f, left, bottom - bulbH * 0.55f, left, bottom)
            lineTo(right, bottom)
            cubicTo(right, bottom - bulbH * 0.55f, cx + neck, mid + bulbH * 0.28f, cx + neck, mid)
            cubicTo(cx + neck, mid - bulbH * 0.28f, right, top + bulbH * 0.55f, right, top)
            close()
        }

        clipPath(glass) {
            val topSandHeight = bulbH * 0.90f * sandTop
            val bottomSandHeight = bulbH * 0.88f * sandBottom
            if (topSandHeight > 0f) {
                drawRect(
                    color = sand,
                    topLeft = Offset(0f, mid - topSandHeight),
                    size = Size(w, topSandHeight)
                )
            }
            if (bottomSandHeight > 0f) {
                // Gintarinio smėlio kauburėlis apačioje
                val baseHeight = bottomSandHeight * 0.48f
                val peakY = bottom - bottomSandHeight
                val mound = Path().apply {
                    moveTo(0f, bottom)
                    lineTo(0f, bottom - baseHeight)
                    quadraticTo(cx, peakY - 4.dp.toPx(), w, bottom - baseHeight)
                    lineTo(w, bottom)
                    close()
                }
                drawPath(mound, color = sand)
            }
            if (sandTop > 0f) {
                // Krintanti smėlio srovelė
                val streamEnd = (bottom - bottomSandHeight * 0.85f).coerceAtLeast(mid + 4.dp.toPx())
                drawLine(
                    color = sand,
                    start = Offset(cx, mid),
                    end = Offset(cx, streamEnd),
                    strokeWidth = 1.8.dp.toPx()
                )
            }
        }

        drawPath(glass, color = outline, style = Stroke(width = stroke, join = StrokeJoin.Round))
        drawRoundRect(outline, topLeft = Offset(0f, 0f), size = Size(w, capH), cornerRadius = capRadius)
        drawRoundRect(outline, topLeft = Offset(0f, h - capH), size = Size(w, capH), cornerRadius = capRadius)
    }
}

// ---------- Laikotarpio perjungiklis ----------

@Composable
fun PeriodSwitcher(
    label: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    onDateClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnNext by rememberUpdatedState(onNext)
    val swipeThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(swipeThresholdPx) {
                var totalDragX = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDragX = 0f },
                    onHorizontalDrag = { _, dragAmount -> totalDragX += dragAmount },
                    onDragEnd = {
                        when {
                            totalDragX > swipeThresholdPx -> currentOnPrevious()
                            totalDragX < -swipeThresholdPx -> currentOnNext()
                        }
                        totalDragX = 0f
                    },
                    onDragCancel = { totalDragX = 0f }
                )
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Ankstesnis laikotarpis",
                tint = ForestColors.TextPrimary
            )
        }
        val centerMod = if (onDateClick != null) {
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onDateClick)
                .padding(horizontal = 6.dp, vertical = 8.dp)
        } else {
            Modifier
                .weight(1f)
                .padding(horizontal = 6.dp, vertical = 8.dp)
        }
        Row(
            modifier = centerMod,
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onDateClick != null) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Pasirinkti laikotarpį kalendoriuje",
                    tint = ForestColors.Mint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = ForestColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
        IconButton(onClick = onNext) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Kitas laikotarpis",
                tint = ForestColors.TextPrimary
            )
        }
        trailing?.invoke()
    }
}

// ---------- Apatinė navigacija ----------

data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon
)

/**
 * Plūduriuojanti stiklinė 4 skilčių apatinė navigacijos juosta (be jokio centrinio „+“ ar kameros mygtuko).
 * Turi `.navigationBarsPadding()` + `12.dp` apatinį tarpą, kad neužsidengtų sistemine navigacija.
 */
@Composable
fun EmeraldFloatingBottomBar(
    tabs: List<BottomTab>,
    currentRoute: String?,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = ForestColors.IsDark
    val emerald = ForestColors.Emerald
    val pillShape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(
                    elevation = if (isDark) 14.dp else 6.dp,
                    shape = pillShape,
                    ambientColor = emerald.copy(alpha = 0.45f),
                    spotColor = emerald.copy(alpha = 0.45f)
                )
                .clip(pillShape)
                .background(
                    if (isDark) {
                        Brush.verticalGradient(
                            colors = listOf(Color(0xF00E2018), Color(0xF508130E))
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFAFFFFFF), Color(0xF5F2F8F5))
                        )
                    }
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            emerald.copy(alpha = if (isDark) 0.50f else 0.30f),
                            emerald.copy(alpha = if (isDark) 0.16f else 0.12f),
                            emerald.copy(alpha = if (isDark) 0.36f else 0.22f)
                        )
                    ),
                    shape = pillShape
                )
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                EmeraldBottomBarItem(
                    tab = tab,
                    selected = currentRoute == tab.route,
                    onClick = { onTabSelected(tab.route) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun EmeraldBottomBarItem(
    tab: BottomTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emerald = ForestColors.Emerald
    val mint = ForestColors.Mint
    val isDark = ForestColors.IsDark
    val activePillBg by animateColorAsState(
        targetValue = if (selected) emerald.copy(alpha = if (isDark) 0.22f else 0.16f) else Color.Transparent,
        label = "emeraldTabPill"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) mint else ForestColors.TextSecondary,
        label = "emeraldTabContent"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 30.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(activePillBg)
                .then(
                    if (selected) {
                        Modifier.border(
                            width = 1.dp,
                            color = emerald.copy(alpha = if (isDark) 0.50f else 0.35f),
                            shape = RoundedCornerShape(14.dp)
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.icon,
                contentDescription = tab.label,
                tint = contentColor,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = tab.label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Tamsiai žalia juosta (#16211B): 2 skiltys kairėje, 2 dešinėje,
 * centre – iškilęs mėtinis kameros mygtukas.
 */
@Composable
fun ForestBottomBar(
    tabs: List<BottomTab>,
    currentRoute: String?,
    onTabSelected: (String) -> Unit,
    onCameraClick: () -> Unit
) {
    val cameraShape = RoundedCornerShape(18.dp)
    val strings = LocalAppStrings.current
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .padding(top = 20.dp)
                .fillMaxWidth()
                .background(ForestColors.BottomBar)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(ForestColors.CardBorder)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(70.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.take(2).forEach { tab ->
                    BottomBarItem(
                        tab = tab,
                        selected = currentRoute == tab.route,
                        onClick = { onTabSelected(tab.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.width(80.dp))
                tabs.drop(2).forEach { tab ->
                    BottomBarItem(
                        tab = tab,
                        selected = currentRoute == tab.route,
                        onClick = { onTabSelected(tab.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(64.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = cameraShape,
                    ambientColor = ForestColors.Mint,
                    spotColor = ForestColors.Mint
                )
                .clip(cameraShape)
                .background(ForestColors.Mint)
                .clickable(onClick = onCameraClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PhotoCamera,
                contentDescription = strings.takePhotoDesc,
                tint = ForestColors.OnAccent,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun BottomBarItem(
    tab: BottomTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillColor by animateColorAsState(
        targetValue = if (selected) ForestColors.AmberDark else Color.Transparent,
        label = "bottomPill"
    )
    val contentColor = if (selected) ForestColors.TextPrimary else ForestColors.TextSecondary

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 58.dp, height = 30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(pillColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.icon,
                contentDescription = tab.label,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = tab.label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ---------- Speed-Dial „+“ mygtukas ----------

data class SpeedDialAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

/** Gintarinis „+“ mygtukas, kuris virsta „ד ir į viršų išskleidžia veiksmus. */
@Composable
fun SpeedDialFab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    actions: List<SpeedDialAction>,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        label = "fabRotation"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
        ) {
            Column(
                modifier = Modifier.padding(end = 5.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                actions.forEach { action ->
                    val labelShape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            onExpandedChange(false)
                            action.onClick()
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(labelShape)
                                .background(ForestColors.Card)
                                .border(1.dp, ForestColors.CardBorder, labelShape)
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = ForestColors.TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(ForestColors.AmberDark),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.label,
                                tint = ForestColors.Amber,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { onExpandedChange(!expanded) },
            containerColor = ForestColors.Amber,
            contentColor = ForestColors.OnAccent,
            shape = RoundedCornerShape(18.dp),
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = if (expanded) "Uždaryti meniu" else "Pridėti",
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer { rotationZ = rotation }
            )
        }
    }
}
