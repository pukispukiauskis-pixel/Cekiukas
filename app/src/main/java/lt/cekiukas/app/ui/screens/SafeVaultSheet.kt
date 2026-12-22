package lt.cekiukas.app.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lt.cekiukas.app.data.local.SafeVaultEntry
import lt.cekiukas.app.ui.components.AutoResizeAmountText
import lt.cekiukas.app.ui.components.pressScaleClickable
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters
import kotlin.math.roundToInt

private val QUICK_GOAL_CHIPS = listOf("Rezervas", "Atostogos", "Nenumatytoms")
private val QUICK_AMOUNTS = listOf(50.0, 100.0, 200.0)

/**
 * „Apsaugotas seifas“ (`ModalBottomSheet`) – atsidaro paspaudus ant pagrindinio biudžeto rutulio.
 * Leidžia užrakinti dalį mėnesio likučio į seifą (saugoma lokaliai SharedPreferences, be DB pakeitimų)
 * ir bet kada atrakinti atgal į laisvą mėnesio likutį.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProtectedSafeVaultSheet(
    monthLabel: String,
    freeRemaining: Double,
    lockedAmount: Double,
    entries: List<SafeVaultEntry>,
    onLockFunds: (title: String, amount: Double) -> Unit,
    onUnlockEntry: (entryId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val gold = ForestColors.ChampagneGold
    val mint = ForestColors.Mint
    val emerald = ForestColors.Emerald
    val coral = ForestColors.Coral

    var goalTitle by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }

    val maxLockable = freeRemaining.coerceAtLeast(0.0)
    val parsedAmount = Formatters.parseDecimalInput(amountText)
    val exceedsLimit = parsedAmount != null && parsedAmount > maxLockable + 0.005
    val canLock = parsedAmount != null && parsedAmount > 0.0 && !exceedsLimit && maxLockable > 0.0

    fun addQuickAmount(delta: Double) {
        if (maxLockable <= 0.0) return
        val current = Formatters.parseDecimalInput(amountText)?.coerceAtLeast(0.0) ?: 0.0
        val next = ((current + delta).coerceAtMost(maxLockable) * 100.0).roundToInt() / 100.0
        amountText = Formatters.formatPriceInput(next)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF06110C),
        scrimColor = Color.Black.copy(alpha = 0.70f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 42.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(gold.copy(alpha = 0.55f))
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
                            gold.copy(alpha = 0.55f),
                            emerald.copy(alpha = 0.30f),
                            Color.White.copy(alpha = 0.08f)
                        )
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0A1712), Color(0xFF06100C))
                    )
                )
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Antraštė
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF06110C))
                            .border(1.dp, gold.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = gold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Apsaugotas seifas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = monthLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ForestColors.TextSecondary
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f))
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

            Text(
                text = "Užrakinkite dalį mėnesio likučio – rutulys rodys tik realiai laisvus pinigus.",
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.TextSecondary
            )

            // Suvestinė: Laisvas likutis | Užrakinta seife
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF06110C))
                        .border(1.dp, emerald.copy(alpha = 0.40f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Laisvas likutis",
                        style = MaterialTheme.typography.labelSmall,
                        color = ForestColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AutoResizeAmountText(
                        text = Formatters.formatEur(freeRemaining),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = if (freeRemaining < 0.0) coral else mint,
                        maxFontSize = 18.sp,
                        minFontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF06110C))
                        .border(1.dp, gold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = gold,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Užrakinta seife",
                            style = MaterialTheme.typography.labelSmall,
                            color = ForestColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    AutoResizeAmountText(
                        text = Formatters.formatEur(lockedAmount),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = gold,
                        maxFontSize = 18.sp,
                        minFontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            // Greitas atidėjimas
            Text(
                text = "Greitas atidėjimas",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            // Greito tikslo kapsulės
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QUICK_GOAL_CHIPS.forEach { preset ->
                    val selected = goalTitle.equals(preset, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) emerald.copy(alpha = 0.22f) else Color(0xFF06110C))
                            .border(
                                width = 1.dp,
                                color = if (selected) gold.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.16f),
                                shape = CircleShape
                            )
                            .pressScaleClickable(pressedScale = 0.94f) { goalTitle = preset }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = preset,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) gold else ForestColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            OutlinedTextField(
                value = goalTitle,
                onValueChange = { goalTitle = it },
                label = { Text("Tikslo pavadinimas") },
                placeholder = { Text("Pvz., Atostogoms, Rezervas, Pirkiniui") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = gold.copy(alpha = 0.85f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                    focusedLabelColor = gold,
                    unfocusedLabelColor = ForestColors.TextSecondary,
                    focusedContainerColor = Color(0xFF06110C),
                    unfocusedContainerColor = Color(0xFF06110C),
                    cursorColor = gold
                ),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Suma užrakinimui (€)") },
                placeholder = { Text("0,00") },
                suffix = { Text("€", color = gold, fontWeight = FontWeight.Bold) },
                singleLine = true,
                isError = exceedsLimit,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = gold.copy(alpha = 0.85f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                    errorBorderColor = coral,
                    focusedLabelColor = gold,
                    unfocusedLabelColor = ForestColors.TextSecondary,
                    focusedContainerColor = Color(0xFF06110C),
                    unfocusedContainerColor = Color(0xFF06110C),
                    cursorColor = gold
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Greiti sumų mygtukai (+50 €, +100 €, +200 €)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QUICK_AMOUNTS.forEach { step ->
                    val enabled = maxLockable > 0.0
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(Color(0xFF06110C))
                            .border(
                                width = 1.dp,
                                color = if (enabled) gold.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f),
                                shape = CircleShape
                            )
                            .pressScaleClickable(enabled = enabled, pressedScale = 0.94f) {
                                addQuickAmount(step)
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AutoResizeAmountText(
                            text = "+${step.toInt()} €",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (enabled) gold else ForestColors.TextSecondary.copy(alpha = 0.45f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (exceedsLimit) {
                Text(
                    text = "Negalima užrakinti daugiau nei laisvas mėnesio likutis (${Formatters.formatEur(maxLockable)}).",
                    style = MaterialTheme.typography.labelSmall,
                    color = coral
                )
            } else if (maxLockable <= 0.0) {
                Text(
                    text = "Šiuo metu laisvo mėnesio likučio užrakinimui nėra. Pridėkite pajamas arba atrakinkite esamą tikslą.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ForestColors.TextSecondary
                )
            }

            Button(
                onClick = {
                    val amt = parsedAmount ?: return@Button
                    if (amt > 0.0 && amt <= maxLockable + 0.005) {
                        val safeAmt = amt.coerceAtMost(maxLockable)
                        onLockFunds(goalTitle.trim().ifBlank { "Rezervas" }, safeAmt)
                        goalTitle = ""
                        amountText = ""
                    }
                },
                enabled = canLock,
                colors = ButtonDefaults.buttonColors(
                    containerColor = gold,
                    contentColor = Color(0xFF04120C),
                    disabledContainerColor = Color.White.copy(alpha = 0.10f),
                    disabledContentColor = ForestColors.TextSecondary
                ),
                shape = CircleShape,
                contentPadding = PaddingValues(vertical = 13.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Užrakinti seife",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            // Užrakintų tikslų sąrašas šiam mėnesiui
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            Text(
                text = "Užrakinti tikslai (${entries.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            if (entries.isEmpty()) {
                Text(
                    text = "Šį mėnesį seife dar nėra užrakintų tikslų.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    entries.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF06110C))
                                .border(1.dp, gold.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = gold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoResizeAmountText(
                                text = Formatters.formatEur(entry.amount),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = gold,
                                textAlign = TextAlign.End,
                                modifier = Modifier
                                    .widthIn(max = 96.dp)
                                    .wrapContentWidth(Alignment.End)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(emerald.copy(alpha = 0.16f))
                                    .border(1.dp, mint.copy(alpha = 0.45f), CircleShape)
                                    .pressScaleClickable(pressedScale = 0.93f) { onUnlockEntry(entry.id) }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LockOpen,
                                    contentDescription = "Atrakinti",
                                    tint = mint,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Atrakinti",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = mint,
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
