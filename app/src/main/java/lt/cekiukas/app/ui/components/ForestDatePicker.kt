package lt.cekiukas.app.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

/**
 * Patikimas datos laukas su kalendoriaus ikona: skaidrus paspaudžiamas `Box` sluoksnis ant viršaus
 * užtikrina, kad `OutlinedTextField` nesulaikytų paspaudimo ir kalendorius atsidarytų po PIRMO bakstelėjimo.
 */
@Composable
fun ForestDateField(
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Pasirinkti datą",
                    tint = ForestColors.Mint
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
        )
    }
}

/**
 * Material 3 kalendoriaus dialogas su:
 * - lietuviška lokale (`lt-LT`, savaitė prasideda nuo pirmadienio)
 * - Dark Forest Green spalvomis (#1A241E fonas, #7BD8A8 pasirinkta diena).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForestDatePickerDialog(
    initialDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val currentConfig = LocalConfiguration.current
    val localizedConfig = remember(currentConfig, strings.localeTag) {
        Configuration(currentConfig).apply {
            setLocale(Locale.forLanguageTag(strings.localeTag))
        }
    }

    CompositionLocalProvider(LocalConfiguration provides localizedConfig) {
        val initialMillis = remember(initialDate) {
            initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

        val forestDateColors = DatePickerDefaults.colors(
            containerColor = ForestColors.Card,
            titleContentColor = ForestColors.TextSecondary,
            headlineContentColor = ForestColors.TextPrimary,
            weekdayContentColor = ForestColors.TextSecondary,
            subheadContentColor = ForestColors.TextPrimary,
            navigationContentColor = ForestColors.TextPrimary,
            yearContentColor = ForestColors.TextPrimary,
            disabledYearContentColor = ForestColors.TextSecondary.copy(alpha = 0.4f),
            currentYearContentColor = ForestColors.Mint,
            selectedYearContentColor = ForestColors.OnAccent,
            selectedYearContainerColor = ForestColors.Mint,
            dayContentColor = ForestColors.TextPrimary,
            disabledDayContentColor = ForestColors.TextSecondary.copy(alpha = 0.4f),
            selectedDayContentColor = ForestColors.OnAccent,
            selectedDayContainerColor = ForestColors.Mint,
            todayContentColor = ForestColors.Mint,
            todayDateBorderColor = ForestColors.Mint,
            dividerColor = ForestColors.CardBorder
        )

        DatePickerDialog(
            onDismissRequest = onDismiss,
            colors = DatePickerDefaults.colors(containerColor = ForestColors.Card),
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = pickerState.selectedDateMillis?.let { millis ->
                            Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        } ?: initialDate
                        onDateSelected(selected)
                    }
                ) {
                    Text(
                        text = strings.select,
                        color = ForestColors.Mint,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(strings.cancel, color = ForestColors.TextSecondary)
                }
            }
        ) {
            DatePicker(
                state = pickerState,
                colors = forestDateColors
            )
        }
    }
}
