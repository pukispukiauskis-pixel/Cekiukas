package lt.cekiukas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fireplace
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.ui.components.AutoResizeAmountText
import lt.cekiukas.app.ui.components.CategoryIconCircle
import lt.cekiukas.app.ui.components.CategoryPickerDialog
import lt.cekiukas.app.ui.components.ForestCard
import lt.cekiukas.app.ui.components.ForestDateField
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate

private data class UtilityBillTemplate(
    val id: String,
    val label: String,
    val defaultProvider: String,
    val icon: ImageVector,
    val accentColor: Color,
    val category: String,
    val subcategory: String,
    val defaultUnit: String,
    val defaultRecurring: Boolean,
    val isCustomOther: Boolean = false
)

private val UTILITY_TEMPLATES_ROW_1 = listOf(
    UtilityBillTemplate(
        id = "elektra",
        label = "Elektra (Ignitis)",
        defaultProvider = "Elektra (Ignitis)",
        icon = Icons.Default.Bolt,
        accentColor = Color(0xFFEBB44B),
        category = CategoryCatalog.BUSTAS_IR_KOMUNALINES,
        subcategory = "Elektra",
        defaultUnit = "kWh",
        defaultRecurring = true
    ),
    UtilityBillTemplate(
        id = "vanduo",
        label = "Vanduo",
        defaultProvider = "Vanduo",
        icon = Icons.Default.WaterDrop,
        accentColor = Color(0xFF42A5F5),
        category = CategoryCatalog.BUSTAS_IR_KOMUNALINES,
        subcategory = "Vanduo",
        defaultUnit = "m³",
        defaultRecurring = true
    ),
    UtilityBillTemplate(
        id = "dujos",
        label = "Dujos",
        defaultProvider = "Dujos",
        icon = Icons.Default.LocalFireDepartment,
        accentColor = Color(0xFFFF7043),
        category = CategoryCatalog.BUSTAS_IR_KOMUNALINES,
        subcategory = "Dujos",
        defaultUnit = "m³",
        defaultRecurring = true
    ),
    UtilityBillTemplate(
        id = "sildymas",
        label = "Šildymas (centrinis)",
        defaultProvider = "Šildymas (centrinis)",
        icon = Icons.Default.Thermostat,
        accentColor = Color(0xFFFF8A65),
        category = CategoryCatalog.BUSTAS_IR_KOMUNALINES,
        subcategory = "Šildymas",
        defaultUnit = "kWh",
        defaultRecurring = true
    ),
    UtilityBillTemplate(
        id = "malkos",
        label = "Malkos",
        defaultProvider = "Malkos",
        icon = Icons.Default.Forest,
        accentColor = Color(0xFF8D6E63),
        category = CategoryCatalog.KURAS_IR_SILDYMAS,
        subcategory = "Malkos",
        defaultUnit = "m³ (erdv.)",
        defaultRecurring = false
    )
)

private val UTILITY_TEMPLATES_ROW_2 = listOf(
    UtilityBillTemplate(
        id = "briketai",
        label = "Briketai / Durpės",
        defaultProvider = "Briketai / Durpės",
        icon = Icons.Default.Fireplace,
        accentColor = Color(0xFFE67E22),
        category = CategoryCatalog.KURAS_IR_SILDYMAS,
        subcategory = "Briketai / Durpės",
        defaultUnit = "t",
        defaultRecurring = false
    ),
    UtilityBillTemplate(
        id = "internetas",
        label = "Internetas / TV",
        defaultProvider = "Internetas / TV",
        icon = Icons.Default.Wifi,
        accentColor = Color(0xFF26A69A),
        category = CategoryCatalog.BUSTAS_IR_KOMUNALINES,
        subcategory = "Internetas ir ryšys",
        defaultUnit = "",
        defaultRecurring = true
    ),
    UtilityBillTemplate(
        id = "atliekos",
        label = "Atliekos",
        defaultProvider = "Atliekos",
        icon = Icons.Default.DeleteOutline,
        accentColor = Color(0xFF78909C),
        category = CategoryCatalog.BUSTAS_IR_KOMUNALINES,
        subcategory = "Atliekos",
        defaultUnit = "",
        defaultRecurring = true
    ),
    UtilityBillTemplate(
        id = "bendrija",
        label = "Bendrija / Namas",
        defaultProvider = "Bendrija / Namas",
        icon = Icons.Default.Apartment,
        accentColor = Color(0xFFA1887F),
        category = CategoryCatalog.BUSTAS_IR_KOMUNALINES,
        subcategory = "Nuoma ir administravimas",
        defaultUnit = "",
        defaultRecurring = true
    ),
    UtilityBillTemplate(
        id = "kita",
        label = "+ Kita",
        defaultProvider = "",
        icon = Icons.Default.Add,
        accentColor = Color(0xFF7BD8A8),
        category = CategoryCatalog.KITA,
        subcategory = "Kita",
        defaultUnit = "",
        defaultRecurring = false,
        isCustomOther = true
    )
)

private val UTILITY_UNIT_OPTIONS = listOf(
    "" to "Be vieneto",
    "kWh" to "kWh",
    "MWh" to "MWh",
    "m³" to "m³",
    "m³ (erdv.)" to "m³ (erdv.)",
    "t" to "t",
    "kg" to "kg",
    "vnt." to "vnt."
)

/**
 * Atskiras ekranas „Nauja komunalinė sąskaita“ (paantraštė: „Įveskite išlaidas be čekio“),
 * skirtas greitai įvesti komunalines sąskaitas, šildymo kurą ir kitas išlaidas be čekio nuotraukos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UtilityBillScreen(
    electricityTariffZones: Int = 1,
    onElectricityTariffZonesChange: (Int) -> Unit = {},
    onBack: () -> Unit,
    onSave: (
        providerName: String,
        amount: Double,
        category: String,
        subcategory: String,
        dateIso: String,
        quantity: Double?,
        unit: String?,
        quantityDisplayOverride: String?,
        notes: String?,
        addToRecurring: Boolean
    ) -> Unit
) {
    var selectedTemplateId by rememberSaveable { mutableStateOf<String?>(null) }
    var category by rememberSaveable { mutableStateOf(CategoryCatalog.BUSTAS_IR_KOMUNALINES) }
    var subcategory by rememberSaveable { mutableStateOf("Elektra") }
    var providerName by rememberSaveable { mutableStateOf("") }
    var selectedDateIso by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var quantityText by rememberSaveable { mutableStateOf("") }
    var dayKwhText by rememberSaveable { mutableStateOf("") }
    var nightKwhText by rememberSaveable { mutableStateOf("") }
    var selectedUnit by rememberSaveable { mutableStateOf("kWh") }
    var notesText by rememberSaveable { mutableStateOf("") }
    var addToRecurring by rememberSaveable { mutableStateOf(true) }

    var showCategoryPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var unitMenuExpanded by remember { mutableStateOf(false) }

    val selectedDate = remember(selectedDateIso) {
        runCatching { LocalDate.parse(selectedDateIso) }.getOrElse { LocalDate.now() }
    }
    val isElectricitySelected = selectedTemplateId == "elektra"
    val useTwoZones = isElectricitySelected && electricityTariffZones == 2
    val parsedAmount = Formatters.parseDecimalInput(amountText) ?: 0.0
    val parsedQuantity = Formatters.parseDecimalInput(quantityText)?.takeIf { it > 0.0 }
    val parsedDayKwh = Formatters.parseDecimalInput(dayKwhText)?.takeIf { it >= 0.0 }
    val parsedNightKwh = Formatters.parseDecimalInput(nightKwhText)?.takeIf { it >= 0.0 }
    val hasTwoZoneInput = parsedDayKwh != null || parsedNightKwh != null
    val dayKwhValue = parsedDayKwh ?: 0.0
    val nightKwhValue = parsedNightKwh ?: 0.0
    val totalTwoZoneKwh = (dayKwhValue + nightKwhValue).takeIf { hasTwoZoneInput && it > 0.0 }
    val normalizedCategory = CategoryCatalog.normalizeCategory(category)
    val categoryDef = CategoryCatalog.definitionFor(normalizedCategory)
    val canSave = parsedAmount > 0.0 && (providerName.isNotBlank() || selectedTemplateId != null)

    fun applyTemplate(template: UtilityBillTemplate) {
        selectedTemplateId = template.id
        category = template.category
        subcategory = template.subcategory
        providerName = if (template.isCustomOther) "" else template.defaultProvider
        selectedUnit = template.defaultUnit
        if (template.defaultUnit.isBlank()) {
            quantityText = ""
        }
        if (template.id != "elektra") {
            dayKwhText = ""
            nightKwhText = ""
        }
        addToRecurring = template.defaultRecurring
    }

    Scaffold(
        containerColor = ForestColors.Background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ForestColors.Background,
                    titleContentColor = ForestColors.TextPrimary,
                    navigationIconContentColor = ForestColors.TextPrimary
                ),
                title = {
                    Column {
                        Text(
                            text = "Nauja komunalinė sąskaita",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Būsto ir šildymo išlaidos",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Atgal"
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = ForestColors.Card,
                tonalElevation = 4.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = ForestColors.CardBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Suma",
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary
                            )
                            AutoResizeAmountText(
                                text = Formatters.formatEur(parsedAmount),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (parsedAmount > 0.0) ForestColors.Mint else ForestColors.TextPrimary,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Button(
                            onClick = {
                                val resolvedProvider = providerName.trim().ifBlank {
                                    subcategory.ifBlank { normalizedCategory }
                                }
                                val finalQuantity: Double?
                                val finalUnit: String?
                                val finalQuantityDisplay: String?
                                if (useTwoZones) {
                                    finalQuantity = totalTwoZoneKwh
                                    finalUnit = if (totalTwoZoneKwh != null) "kWh" else null
                                    finalQuantityDisplay = totalTwoZoneKwh?.let { total ->
                                        "${Formatters.formatQuantity(total)} kWh (D: ${Formatters.formatQuantity(dayKwhValue)} / N: ${Formatters.formatQuantity(nightKwhValue)})"
                                    }
                                } else {
                                    finalQuantity = parsedQuantity
                                    finalUnit = selectedUnit.takeIf { it.isNotBlank() }
                                    finalQuantityDisplay = null
                                }
                                onSave(
                                    resolvedProvider,
                                    parsedAmount,
                                    normalizedCategory,
                                    subcategory.trim().ifBlank { CategoryCatalog.defaultSubcategoryFor(normalizedCategory) },
                                    selectedDate.toString(),
                                    finalQuantity,
                                    finalUnit,
                                    finalQuantityDisplay,
                                    notesText.trim().takeIf { it.isNotBlank() },
                                    addToRecurring
                                )
                            },
                            enabled = canSave,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ForestColors.Mint,
                                contentColor = ForestColors.OnAccent,
                                disabledContainerColor = ForestColors.CardBorder,
                                disabledContentColor = ForestColors.TextSecondary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Išsaugoti sąskaitą",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Greiti šablonai (2 eilučių horizontalus sąrašas su ikonomis)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Greiti šablonai",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = ForestColors.TextSecondary
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UTILITY_TEMPLATES_ROW_1.forEach { template ->
                            UtilityTemplateChip(
                                template = template,
                                selected = selectedTemplateId == template.id,
                                onClick = { applyTemplate(template) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UTILITY_TEMPLATES_ROW_2.forEach { template ->
                            UtilityTemplateChip(
                                template = template,
                                selected = selectedTemplateId == template.id,
                                onClick = { applyTemplate(template) }
                            )
                        }
                    }
                }
            }

            // 2. Kategorijos kortelė su ikona ir mygtuku „Keisti“
            ForestCard(
                onClick = { showCategoryPicker = true },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryIconCircle(
                        category = categoryDef.name,
                        size = 40.dp,
                        iconSize = 20.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kategorija",
                            style = MaterialTheme.typography.labelSmall,
                            color = ForestColors.TextSecondary
                        )
                        Text(
                            text = categoryDef.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subcategory.isNotBlank() && !subcategory.equals(categoryDef.name, ignoreCase = true)) {
                            Text(
                                text = subcategory,
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = { showCategoryPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Keisti", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // 3. Tiekėjas / paslauga
            OutlinedTextField(
                value = providerName,
                onValueChange = { providerName = it },
                label = { Text("Tiekėjas / paslauga") },
                placeholder = { Text("pvz., Elektra (Ignitis), Malkos, Vanduo") },
                singleLine = true,
                trailingIcon = {
                    if (providerName.isNotEmpty()) {
                        IconButton(onClick = { providerName = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Išvalyti",
                                tint = ForestColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // 4. Data / Mėnuo ir Suma (€) vienoje eilutėje greta
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                ForestDateField(
                    value = "${selectedDate.year} ${Formatters.formatShortDate(selectedDate)}",
                    label = "Data / Mėnuo",
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1.08f)
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Suma (€)") },
                    placeholder = { Text("0,00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.92f)
                )
            }

            // 5. Kiekis ir mato vienetai (neprivaloma) + Elektros 1 / 2 zonų pasirinkimas
            ForestCard(contentPadding = PaddingValues(14.dp)) {
                Text(
                    text = "Kiekis ir mato vienetai (neprivaloma)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = ForestColors.TextSecondary
                )
                if (isElectricitySelected) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ForestColors.Background)
                            .border(1.dp, ForestColors.CardBorder, RoundedCornerShape(12.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            1 to "1 zona",
                            2 to "2 zonos (Diena / Naktis)"
                        ).forEach { (zones, label) ->
                            val isSelected = electricityTariffZones == zones
                            Box(
                                modifier = Modifier
                                    .weight(if (zones == 1) 0.72f else 1.28f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isSelected) ForestColors.Mint else Color.Transparent)
                                    .clickable { onElectricityTariffZonesChange(zones) }
                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) ForestColors.OnAccent else ForestColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (useTwoZones) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        OutlinedTextField(
                            value = dayKwhText,
                            onValueChange = { dayKwhText = it },
                            label = { Text("Dieninė (kWh)") },
                            placeholder = { Text("pvz., 110") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = nightKwhText,
                            onValueChange = { nightKwhText = it },
                            label = { Text("Naktinė (kWh)") },
                            placeholder = { Text("pvz., 75") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (totalTwoZoneKwh != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Iš viso: ${Formatters.formatQuantity(totalTwoZoneKwh)} kWh " +
                                "(D: ${Formatters.formatQuantity(dayKwhValue)} + N: ${Formatters.formatQuantity(nightKwhValue)})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ForestColors.TextPrimary
                        )
                        if (parsedAmount > 0.0) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Vidutinė kaina: ${Formatters.formatEur(parsedAmount / totalTwoZoneKwh)} / kWh",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = ForestColors.Mint
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        OutlinedTextField(
                            value = quantityText,
                            onValueChange = { quantityText = it },
                            label = { Text(if (isElectricitySelected) "Kiekis (kWh)" else "Kiekis") },
                            placeholder = { Text(if (isElectricitySelected) "pvz., 185" else "pvz., 6") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.9f)
                        )
                        ExposedDropdownMenuBox(
                            expanded = unitMenuExpanded,
                            onExpandedChange = { unitMenuExpanded = !unitMenuExpanded },
                            modifier = Modifier.weight(1.1f)
                        ) {
                            val unitDisplay = UTILITY_UNIT_OPTIONS.firstOrNull { it.first == selectedUnit }?.second
                                ?: selectedUnit.ifBlank { "Be vieneto" }
                            OutlinedTextField(
                                value = unitDisplay,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Mato vienetas") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitMenuExpanded)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = unitMenuExpanded,
                                onDismissRequest = { unitMenuExpanded = false }
                            ) {
                                UTILITY_UNIT_OPTIONS.forEach { (unitValue, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            selectedUnit = unitValue
                                            unitMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (parsedAmount > 0.0 && parsedQuantity != null && selectedUnit.isNotBlank()) {
                        val unitPrice = parsedAmount / parsedQuantity
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Vieneto kaina: ${Formatters.formatEur(unitPrice)} / $selectedUnit",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = ForestColors.Mint
                        )
                    }
                }
            }

            // 6. Pastabos / komentaras (neprivaloma)
            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it },
                label = { Text("Pastabos / komentaras (neprivaloma)") },
                placeholder = { Text("pvz., 6 erdvmetriai skaldytų malkų žiemai") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // 7. Perjungiklis „Pridėti prie nuolatinių išlaidų (Kartoti kas mėnesį)“
            ForestCard(
                onClick = { addToRecurring = !addToRecurring },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (addToRecurring) ForestColors.Mint.copy(alpha = 0.18f)
                                else ForestColors.CardBorder.copy(alpha = 0.5f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Repeat,
                            contentDescription = null,
                            tint = if (addToRecurring) ForestColors.Mint else ForestColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pridėti prie nuolatinių išlaidų",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ForestColors.TextPrimary
                        )
                        Text(
                            text = if (addToRecurring) {
                                "Kartoti kas mėnesį (${selectedDate.dayOfMonth} d.)"
                            } else {
                                "Kartoti kas mėnesį išjungta (vienkartinis mokėjimas)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = addToRecurring,
                        onCheckedChange = { addToRecurring = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ForestColors.OnAccent,
                            checkedTrackColor = ForestColors.Mint,
                            uncheckedThumbColor = ForestColors.TextSecondary,
                            uncheckedTrackColor = ForestColors.Background,
                            uncheckedBorderColor = ForestColors.CardBorder
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showCategoryPicker) {
        CategoryPickerDialog(
            selectedCategory = normalizedCategory,
            onSelect = { newCat ->
                category = newCat
                val subs = CategoryCatalog.subcategoriesFor(newCat)
                if (subcategory !in subs) {
                    subcategory = subs.firstOrNull() ?: CategoryCatalog.defaultSubcategoryFor(newCat)
                }
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false }
        )
    }

    if (showDatePicker) {
        ForestDatePickerDialog(
            initialDate = selectedDate,
            onDateSelected = { picked ->
                selectedDateIso = picked.toString()
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
private fun UtilityTemplateChip(
    template: UtilityBillTemplate,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    val bgColor = if (selected) ForestColors.Mint else ForestColors.Card
    val borderColor = if (selected) ForestColors.Mint else ForestColors.CardBorder
    val contentColor = if (selected) ForestColors.OnAccent else ForestColors.TextPrimary
    val iconTint = if (selected) ForestColors.OnAccent else template.accentColor

    Row(
        modifier = Modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = template.icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = template.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1
        )
    }
}
