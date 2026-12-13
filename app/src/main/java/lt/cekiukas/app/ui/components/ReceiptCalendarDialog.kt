package lt.cekiukas.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import lt.cekiukas.app.ui.theme.ForestColors
import java.time.LocalDate
import java.time.YearMonth

private val LITHUANIAN_MONTHS_NOMINATIVE = listOf(
    "sausis", "vasaris", "kovas", "balandis", "gegužė", "birželis",
    "liepa", "rugpjūtis", "rugsėjis", "spalis", "lapkritis", "gruodis"
)

private val WEEKDAY_SHORT_LT = listOf("P", "A", "T", "K", "Pn", "Š", "S")

/**
 * Interaktyvus čekių kalendorius:
 * - Mėnesius galima perjungti rodyklėmis arba braukiant į kairę / dešinę.
 * - Dienos, kuriomis yra išsaugotų čekių, pažymėtos akcentiniu taškeliu po skaičiumi.
 * - Bakstelėjus ant dienos, iškart išfiltruojami tik tos dienos čekiai.
 */
@Composable
fun InteractiveReceiptCalendarDialog(
    initialMonth: YearMonth,
    selectedDate: LocalDate?,
    receiptDates: Set<LocalDate>,
    onSelectDate: (LocalDate) -> Unit,
    onClearFilter: () -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember { LocalDate.now() }
    var displayedMonth by remember(initialMonth) { mutableStateOf(initialMonth) }
    val swipeThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }

    val monthLabel = "${displayedMonth.year} m. ${LITHUANIAN_MONTHS_NOMINATIVE[displayedMonth.monthValue - 1]}"
    val firstOfMonth = displayedMonth.atDay(1)
    val leadingEmptyDays = firstOfMonth.dayOfWeek.value - 1 // Monday = 1 -> 0
    val daysInMonth = displayedMonth.lengthOfMonth()
    val totalCells = ((leadingEmptyDays + daysInMonth + 6) / 7) * 7

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForestColors.Card,
        titleContentColor = ForestColors.TextPrimary,
        textContentColor = ForestColors.TextPrimary,
        title = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { displayedMonth = displayedMonth.minusMonths(1) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Ankstesnis mėnuo",
                            tint = ForestColors.TextPrimary
                        )
                    }
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ForestColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    IconButton(onClick = { displayedMonth = displayedMonth.plusMonths(1) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Kitas mėnuo",
                            tint = ForestColors.TextPrimary
                        )
                    }
                }
                Text(
                    text = "Braukite į kairę / dešinę mėnesiui keisti · taškelis žymi čekius",
                    style = MaterialTheme.typography.labelSmall,
                    color = ForestColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(swipeThresholdPx) {
                        var totalDragX = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDragX = 0f },
                            onHorizontalDrag = { _, dragAmount -> totalDragX += dragAmount },
                            onDragEnd = {
                                when {
                                    totalDragX > swipeThresholdPx -> displayedMonth = displayedMonth.minusMonths(1)
                                    totalDragX < -swipeThresholdPx -> displayedMonth = displayedMonth.plusMonths(1)
                                }
                                totalDragX = 0f
                            },
                            onDragCancel = { totalDragX = 0f }
                        )
                    },
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Savaitės dienų antraštės (nuo pirmadienio)
                Row(modifier = Modifier.fillMaxWidth()) {
                    WEEKDAY_SHORT_LT.forEach { dayName ->
                        Text(
                            text = dayName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ForestColors.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Mėnesio dienų tinklelis (6 max eilučių po 7 dienas)
                val weeks = totalCells / 7
                for (week in 0 until weeks) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        for (col in 0 until 7) {
                            val cellIndex = week * 7 + col
                            val dayNum = cellIndex - leadingEmptyDays + 1
                            if (dayNum < 1 || dayNum > daysInMonth) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                )
                            } else {
                                val date = displayedMonth.atDay(dayNum)
                                val hasReceipts = date in receiptDates
                                val isSelected = date == selectedDate
                                val isToday = date == today

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            when {
                                                isSelected -> ForestColors.Mint
                                                hasReceipts -> ForestColors.Mint.copy(alpha = 0.12f)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .then(
                                            if (isToday && !isSelected) {
                                                Modifier.border(
                                                    width = 1.dp,
                                                    color = ForestColors.Mint,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable { onSelectDate(date) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = dayNum.toString(),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (isSelected || hasReceipts || isToday) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            color = when {
                                                isSelected -> ForestColors.OnAccent
                                                hasReceipts -> ForestColors.TextPrimary
                                                else -> ForestColors.TextSecondary
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        !hasReceipts -> Color.Transparent
                                                        isSelected -> ForestColors.OnAccent
                                                        else -> ForestColors.Amber
                                                    }
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Uždaryti", color = ForestColors.Mint, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            if (selectedDate != null) {
                TextButton(onClick = onClearFilter) {
                    Text("Rodyti visą mėnesį", color = ForestColors.Amber)
                }
            }
        }
    )
}
