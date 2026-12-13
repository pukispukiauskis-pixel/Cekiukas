package lt.cekiukas.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lt.cekiukas.app.BuildConfig
import lt.cekiukas.app.data.backup.BackupRestoreMode
import lt.cekiukas.app.data.backup.CsvColumnMapping
import lt.cekiukas.app.data.backup.CsvExportType
import lt.cekiukas.app.data.local.AppLanguage
import lt.cekiukas.app.data.local.AppSettings
import lt.cekiukas.app.data.local.AppThemeMode
import lt.cekiukas.app.data.local.CategoryEntity
import lt.cekiukas.app.data.local.CategoryNode
import lt.cekiukas.app.data.local.CategoryRuleEntity
import lt.cekiukas.app.data.local.ReceiptItemEntity
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.local.RecurringEntryEntity
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.data.model.ProductDictionary
import lt.cekiukas.app.ui.BackupUiState
import lt.cekiukas.app.ui.BudgetPeriods
import lt.cekiukas.app.ui.ModelsUiState
import lt.cekiukas.app.ui.components.ForestCard
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.components.ScreenHeader
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters
import java.math.BigDecimal
import java.time.LocalDate

/** „Daugiau“ skiltis – „Nustatymai“ ekranas tikslia tvarka pagal dizainą. */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    savedApiKey: String,
    selectedModel: String,
    modelsState: ModelsUiState,
    recurringEntries: List<RecurringEntryEntity>,
    learnedRules: List<CategoryRuleEntity>,
    categoryTree: List<CategoryNode>,
    allReceipts: List<ReceiptWithItems>,
    onShowBasketChange: (Boolean) -> Unit,
    onIncludeLoyaltyChange: (Boolean) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onPeriodStartDayChange: (Int) -> Unit,
    onNotifyMonthlyChange: (Boolean) -> Unit,
    onNotifyLimitChange: (Boolean) -> Unit,
    onNotifyWeeklyChange: (Boolean) -> Unit,
    onAddRecurring: (title: String, amount: Double, isIncome: Boolean, day: Int, category: String) -> Unit,
    onDeleteRecurring: (Long) -> Unit,
    onAddCategory: (name: String, iconKey: String, colorHex: Long, parentId: Long?) -> Unit,
    onUpdateCategory: (category: CategoryEntity, newName: String, newIconKey: String, newColorHex: Long) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onSaveCategoryLimits: (limitsById: Map<Long, Double?>, limitsByName: Map<String, Double>) -> Unit,
    onForgetAllRules: () -> Unit,
    onRecategorizeAll: () -> Unit,
    onFixUnrecognizedItem: (ReceiptItemEntity, String) -> Unit,
    backupState: BackupUiState,
    defaultBackupFileName: () -> String,
    defaultCsvFileName: (CsvExportType) -> String,
    onSaveBackupToUri: (Uri) -> Unit,
    onShareBackup: () -> Unit,
    onSaveCsvToUri: (Uri, CsvExportType) -> Unit,
    onShareCsv: (CsvExportType) -> Unit,
    onInspectBackupUri: (Uri) -> Unit,
    onConfirmRestoreBackup: (BackupRestoreMode) -> Unit,
    onInspectExternalImportUri: (Uri) -> Unit,
    onExecuteCsvImport: (CsvColumnMapping) -> Unit,
    onExecuteForeignJsonImport: () -> Unit,
    onDismissBackupDialogs: () -> Unit,
    onSaveOfficialInflation: (BigDecimal?) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onSelectModel: (String) -> Unit,
    onRefreshModels: () -> Unit,
    isCheckingUpdate: Boolean,
    updateStatusMessage: String?,
    onCheckForUpdates: () -> Unit,
    modifier: Modifier = Modifier
) {
    var keyInput by remember(savedApiKey) { mutableStateOf(savedApiKey) }
    var showKey by remember { mutableStateOf(false) }
    var savedKeyBanner by remember { mutableStateOf(false) }

    var startDayInput by remember(settings.periodStartDay) {
        mutableStateOf(settings.periodStartDay.toString())
    }

    var officialInflationInput by remember(settings.officialAnnualInflationPercent) {
        mutableStateOf(
            settings.officialAnnualInflationPercent
                ?.let { Formatters.formatCleanPercentLt(it) }
                .orEmpty()
        )
    }

    val limitInputs = remember(categoryTree, settings.categoryLimits) {
        mutableStateMapOf<Long, String>().apply {
            categoryTree.forEach { node ->
                val value = node.category.monthlyLimit ?: settings.categoryLimits[node.category.name]
                put(node.category.id, if (value != null && value > 0.0) Formatters.formatPriceInput(value) else "")
            }
        }
    }

    var expandedCategoryId by remember { mutableStateOf<Long?>(null) }
    var showCreateMainCategory by remember { mutableStateOf(false) }
    var createSubcategoryParent by remember { mutableStateOf<CategoryEntity?>(null) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var deletingCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    val unrecognizedCount = remember(allReceipts) {
        allReceipts.flatMap { r ->
            r.items.filter { item ->
                val cat = CategoryCatalog.normalizeCategory(item.category)
                cat == CategoryCatalog.KITA || ProductDictionary.lookup(item.name) == null
            }
        }.distinctBy { it.id }.size
    }

    var recurringDialogIsIncome by remember { mutableStateOf<Boolean?>(null) }
    var showUnrecognizedDialog by remember { mutableStateOf(false) }
    var showForgetConfirm by remember { mutableStateOf(false) }
    var showStartDayPicker by remember { mutableStateOf(false) }

    var showBackupCreateDialog by remember { mutableStateOf(false) }
    var showCsvExportDialog by remember { mutableStateOf(false) }
    var pendingCsvTypeForSaf by remember { mutableStateOf(CsvExportType.EXPENSES_AND_INCOMES) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(onSaveBackupToUri) }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let { onSaveCsvToUri(it, pendingCsvTypeForSaf) } }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onInspectBackupUri) }

    val openExternalImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onInspectExternalImportUri) }

    val mintSwitchColors = SwitchDefaults.colors(
        checkedThumbColor = ForestColors.OnAccent,
        checkedTrackColor = ForestColors.Mint,
        uncheckedThumbColor = ForestColors.TextSecondary,
        uncheckedTrackColor = ForestColors.CardBorder
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") { ScreenHeader(title = "Nustatymai") }

        // 1) Kortelė su jungikliu: „Rodyti krepšelio sudėtį“
        item(key = "basket_toggle") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PieChart, contentDescription = null, tint = ForestColors.Mint)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Rodyti krepšelio sudėtį",
                        style = MaterialTheme.typography.titleMedium,
                        color = ForestColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = settings.showBasketComposition,
                        onCheckedChange = onShowBasketChange,
                        colors = mintSwitchColors
                    )
                }
            }
        }

        // 2) Kortelė „Išlaidų skaičiavimas“
        item(key = "spending_calc") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                SectionTitle(icon = Icons.Default.Calculate, title = "Išlaidų skaičiavimas")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Kaip statistikoje ir limituose skaičiuoti pirkinius, už kuriuos sumokėta lojalumo pinigais (MAXIMOS, NORFOS pinigai, Lidl Plus kuponai).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                RadioOptionRow(
                    title = "Tik sumokėti pinigai",
                    subtitle = "Lojalumo pinigais apmokėta dalis į išlaidas neįskaičiuojama",
                    selected = !settings.includeLoyaltyInSpending,
                    onClick = { onIncludeLoyaltyChange(false) }
                )
                RadioOptionRow(
                    title = "Įskaitant lojalumo pinigus",
                    subtitle = "Išlaidos – visa pirkinių vertė po nuolaidų",
                    selected = settings.includeLoyaltyInSpending,
                    onClick = { onIncludeLoyaltyChange(true) }
                )
            }
        }

        // 3) Kortelė „Kalba“ (radijo mygtukai)
        item(key = "language_card") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                SectionTitle(icon = Icons.Default.Language, title = "Kalba")
                Spacer(modifier = Modifier.height(6.dp))
                AppLanguage.entries.forEach { lang ->
                    SimpleRadioRow(
                        title = lang.label,
                        selected = settings.language == lang,
                        onClick = { onLanguageChange(lang) }
                    )
                }
            }
        }

        // 4) Kortelė „Tema“ (radijo mygtukai)
        item(key = "theme_card") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                SectionTitle(icon = Icons.Default.Palette, title = "Tema")
                Spacer(modifier = Modifier.height(6.dp))
                AppThemeMode.entries.forEach { mode ->
                    SimpleRadioRow(
                        title = mode.label,
                        selected = settings.themeMode == mode,
                        onClick = { onThemeModeChange(mode) }
                    )
                }
            }
        }

        // 5) Kortelė „Mėnesio pradžios diena“
        item(key = "period_day") {
            val parsedDay = startDayInput.toIntOrNull()?.coerceIn(1, 31) ?: settings.periodStartDay
            val previewAnchor = BudgetPeriods.anchorMonthFor(LocalDate.now(), parsedDay)
            val previewStart = BudgetPeriods.dateFor(previewAnchor, parsedDay)
            val previewEnd = BudgetPeriods.endFor(previewAnchor, parsedDay)

            ForestCard(contentPadding = PaddingValues(18.dp)) {
                SectionTitle(icon = Icons.Default.CalendarMonth, title = "Mėnesio pradžios diena")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Nurodykite savo atlyginimo ar biudžeto ciklo pradžios dieną. Pagal ją persiskaičiuoja laikotarpiai „Pradžia“ ir „Statistika“ ekranuose.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = startDayInput,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(2)
                        startDayInput = digits
                        digits.toIntOrNull()?.let { d ->
                            if (d in 1..31) onPeriodStartDayChange(d)
                        }
                    },
                    label = { Text("Diena (1–31)") },
                    trailingIcon = {
                        IconButton(onClick = { showStartDayPicker = true }) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Pasirinkti iš kalendoriaus",
                                tint = ForestColors.Mint
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Dabar: ${Formatters.formatPeriodLt(previewStart, previewEnd)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ForestColors.Mint,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showStartDayPicker = true }
                        .padding(vertical = 2.dp)
                )
            }
        }

        // 6) Kortelė „Pranešimai“ (3 jungikliai)
        item(key = "notifications") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                SectionTitle(icon = Icons.Default.Notifications, title = "Pranešimai")
                Spacer(modifier = Modifier.height(8.dp))
                SettingsSwitchRow(
                    title = "Mėnesio apžvalga paruošta",
                    checked = settings.notifyMonthlyOverview,
                    onCheckedChange = onNotifyMonthlyChange,
                    switchColors = mintSwitchColors
                )
                HorizontalDivider(color = ForestColors.CardBorder)
                SettingsSwitchRow(
                    title = "Pasiekta 80 % ir 100 % limito",
                    checked = settings.notifyLimitThreshold,
                    onCheckedChange = onNotifyLimitChange,
                    switchColors = mintSwitchColors
                )
                HorizontalDivider(color = ForestColors.CardBorder)
                SettingsSwitchRow(
                    title = "Priminimas, jei savaitę neįkeltas nė vienas čekis",
                    checked = settings.notifyWeeklyReminder,
                    onCheckedChange = onNotifyWeeklyChange,
                    switchColors = mintSwitchColors
                )
            }
        }

        // 7) Kortelė „Pasikartojantys mokėjimai“ (du apvesti mygtukai)
        item(key = "recurring") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                SectionTitle(icon = Icons.Default.Repeat, title = "Pasikartojantys mokėjimai")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Atėjus pasirinktai mėnesio dienai programėlė gali automatiškai sukurti reguliarių išlaidų ar pajamų įrašus.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { recurringDialogIsIncome = false },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Mokėjimas")
                    }
                    OutlinedButton(
                        onClick = { recurringDialogIsIncome = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pajamos")
                    }
                }

                if (recurringEntries.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = ForestColors.CardBorder)
                    recurringEntries.forEachIndexed { idx, entry ->
                        if (idx > 0) HorizontalDivider(color = ForestColors.CardBorder)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ForestColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${entry.dayOfMonth} d. · ${if (entry.isIncome) "Pajamos" else entry.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ForestColors.TextSecondary
                                )
                            }
                            Text(
                                text = "${if (entry.isIncome) "+" else "-"}${Formatters.formatEur(entry.amount)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (entry.isIncome) ForestColors.Mint else ForestColors.Coral
                            )
                            IconButton(
                                onClick = { onDeleteRecurring(entry.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Ištrinti",
                                    tint = ForestColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 8) Kortelė „Kategorijos ir subkategorijos“ (virš „Mėnesio limitai“)
        item(key = "category_management") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionTitle(icon = Icons.Default.Category, title = "Kategorijos ir subkategorijos")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Kurkite savo kategorijas ir subkategorijas, keiskite jų spalvas bei ikonas. Pakeitimai iškart pritaikomi visoje programėlėje ir DI analizėje.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showCreateMainCategory = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp), tint = ForestColors.Mint)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nauja kategorija", color = ForestColors.Mint, fontWeight = FontWeight.SemiBold)
                }

                if (categoryTree.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = ForestColors.CardBorder)

                    categoryTree.forEachIndexed { idx, node ->
                        val cat = node.category
                        val isExpanded = expandedCategoryId == cat.id
                        val catColor = Color(cat.colorHex)

                        if (idx > 0) HorizontalDivider(color = ForestColors.CardBorder)

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedCategoryId = if (isExpanded) null else cat.id
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(catColor.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryCatalog.iconForKey(cat.iconKey),
                                        contentDescription = cat.name,
                                        tint = catColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ForestColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${node.subcategories.size} subkat.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ForestColors.TextSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { editingCategory = cat },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Redaguoti",
                                        tint = ForestColors.TextSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                if (!cat.isSystem) {
                                    IconButton(
                                        onClick = { deletingCategory = cat },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Ištrinti",
                                            tint = ForestColors.Coral,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (isExpanded) "Suskleisti" else "Išskleisti",
                                    tint = ForestColors.TextSecondary,
                                    modifier = Modifier.size(20.dp)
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
                                        .padding(start = 20.dp, bottom = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    node.subcategories.forEach { sub ->
                                        val subColor = Color(sub.colorHex)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(subColor)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = sub.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = ForestColors.TextPrimary,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            IconButton(
                                                onClick = { editingCategory = sub },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "Redaguoti subkategoriją",
                                                    tint = ForestColors.TextSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            if (!sub.isSystem) {
                                                IconButton(
                                                    onClick = { deletingCategory = sub },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteOutline,
                                                        contentDescription = "Ištrinti subkategoriją",
                                                        tint = ForestColors.Coral,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    TextButton(
                                        onClick = { createSubcategoryParent = cat },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = ForestColors.Mint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Subkategorija",
                                            color = ForestColors.Mint,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 9) Skiltis „Mėnesio limitai“ – dinamiškai generuojama iš Room DB kategorijų
        item(key = "category_limits") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Mėnesio limitai",
                    style = MaterialTheme.typography.titleLarge,
                    color = ForestColors.TextPrimary
                )
                Text(
                    text = "Pasiekus 80 % arba 100 % kategorijos mėnesio limito, pagrindiniame ekrane parodysime įspėjimą.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )

                Spacer(modifier = Modifier.height(2.dp))

                categoryTree.forEach { node ->
                    val cat = node.category
                    val catColor = Color(cat.colorHex)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(catColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CategoryCatalog.iconForKey(cat.iconKey),
                                contentDescription = cat.name,
                                tint = catColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = ForestColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedTextField(
                            value = limitInputs[cat.id].orEmpty(),
                            onValueChange = { limitInputs[cat.id] = it },
                            placeholder = { Text("€") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.width(114.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = {
                        val limitsById = mutableMapOf<Long, Double?>()
                        val limitsByName = mutableMapOf<String, Double>()
                        categoryTree.forEach { node ->
                            val raw = limitInputs[node.category.id].orEmpty()
                            val amt = Formatters.parseDecimalInput(raw)?.takeIf { it > 0.0 }
                            limitsById[node.category.id] = amt
                            if (amt != null) {
                                limitsByName[node.category.name] = amt
                            }
                        }
                        onSaveCategoryLimits(limitsById, limitsByName)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestColors.Mint,
                        contentColor = ForestColors.OnAccent
                    ),
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Išsaugoti limitus", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 9) Kortelė „Kategorijų mokymasis“
        item(key = "category_learning") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                SectionTitle(icon = Icons.Default.Psychology, title = "Kategorijų mokymasis")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Rankiniai kategorijų pakeitimai įsimenami ir automatiškai pritaikomi naujiems čekiams.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Įsimintų prekių: ${learnedRules.size}",
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestColors.Mint
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showForgetConfirm = true },
                    enabled = learnedRules.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pamiršti visus pataisymus")
                }
            }
        }

        // 10) Kortelė „Prekių žodynas“ (du apvesti mygtukai)
        item(key = "product_dictionary") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                SectionTitle(icon = Icons.AutoMirrored.Filled.MenuBook, title = "Prekių žodynas")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Perskirstykite visas išsaugotas prekes pagal integruotą lietuvišką žodyną ir savo pataisymus arba peržiūrėkite neatpažintas prekes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onRecategorizeAll,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Perskirstyti visas prekes pagal žodyną")
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showUnrecognizedDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Neatpažintos prekės ($unrecognizedCount)")
                }
            }
        }

        // 11) Kortelė „Atsarginė kopija ir eksportas“ (virš „Mano infliacija“ / Gemini API)
        item(key = "backup_and_export") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                SectionTitle(icon = Icons.Default.CloudDownload, title = "Atsarginė kopija ir eksportas")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Sukurkite pilną duomenų kopiją su čekiais, kategorijomis ir limitais. Išsaugokite ją telefone, Google Drive ar pasidalykite el. paštu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showBackupCreateDialog = true },
                        enabled = !backupState.isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestColors.Mint,
                            contentColor = ForestColors.OnAccent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (backupState.isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ForestColors.OnAccent
                            )
                        } else {
                            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sukurti atsarginę kopiją (.json)", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        enabled = !backupState.isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.Restore,
                            contentDescription = null,
                            tint = ForestColors.Mint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Atkurti iš kopijos (.json)", color = ForestColors.TextPrimary)
                    }

                    OutlinedButton(
                        onClick = { showCsvExportDialog = true },
                        enabled = !backupState.isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.TableChart,
                            contentDescription = null,
                            tint = ForestColors.Mint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Eksportuoti į CSV (Excel)", color = ForestColors.TextPrimary)
                    }

                    OutlinedButton(
                        onClick = {
                            openExternalImportLauncher.launch(
                                arrayOf("text/*", "application/json", "application/octet-stream", "*/*")
                            )
                        },
                        enabled = !backupState.isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.UploadFile,
                            contentDescription = null,
                            tint = ForestColors.Mint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Importuoti iš CSV / kitos programėlės", color = ForestColors.TextPrimary)
                    }
                }
            }
        }

        // 12) Kortelė „Mano infliacija“ (virš Gemini API kortelės)
        item(key = "official_inflation") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                SectionTitle(icon = Icons.AutoMirrored.Filled.TrendingUp, title = "Mano infliacija")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Įveskite šalies infliaciją (pvz., iš Valstybės duomenų agentūros) – „Mano infliacija“ parodys palyginimą. Programėlė nieko nesisiunčia.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = officialInflationInput,
                        onValueChange = { officialInflationInput = it },
                        label = { Text("Oficiali metinė infliacija, %") },
                        placeholder = { Text("pvz., 4,8") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val parsed = Formatters.parseCleanPercent(officialInflationInput)
                            onSaveOfficialInflation(parsed)
                            officialInflationInput = parsed
                                ?.let { Formatters.formatCleanPercentLt(it.toDouble()) }
                                .orEmpty()
                        }
                    ) {
                        Text(
                            text = "Išsaugoti",
                            color = ForestColors.Mint,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 12) Esama Gemini API rakto kortelė
        item(key = "gemini_key") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                SectionTitle(icon = Icons.Default.Key, title = "Gemini API raktas")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Raktas saugomas šifruotai tik jūsų telefone (EncryptedSharedPreferences) ir naudojamas tik čekių analizei.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = {
                        keyInput = it
                        savedKeyBanner = false
                    },
                    label = { Text("Įklijuokite Gemini API raktą") },
                    placeholder = { Text("AIzaSy...") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showKey) "Slėpti raktą" else "Rodyti raktą"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            onSaveApiKey(keyInput)
                            savedKeyBanner = true
                        },
                        enabled = keyInput.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Išsaugoti")
                    }
                    if (savedApiKey.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                onClearApiKey()
                                keyInput = ""
                                savedKeyBanner = false
                            }
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ištrinti")
                        }
                    }
                }
                if (savedKeyBanner || savedApiKey.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = ForestColors.Mint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (savedKeyBanner) "API raktas išsaugotas! Tikrinami aktyvūs modeliai…" else "API raktas yra sukonfigūruotas",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.Mint
                        )
                    }
                }
            }
        }

        // 12) Esama DI modelio kortelė
        item(key = "gemini_model") {
            ForestCard(contentPadding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle(icon = Icons.Default.SmartToy, title = "DI modelis („Flash“)")
                    }
                    FilledTonalButton(
                        onClick = onRefreshModels,
                        enabled = !modelsState.isLoading && savedApiKey.isNotBlank()
                    ) {
                        if (modelsState.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Atnaujinti")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Aktyvus modelis: $selectedModel",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ForestColors.Mint
                )
                modelsState.statusMessage?.let { status ->
                    Text(text = status, style = MaterialTheme.typography.bodySmall, color = ForestColors.TextSecondary)
                }
                modelsState.errorMessage?.let { error ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                modelsState.models.forEachIndexed { index, model ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectModel(model.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedModel == model.id, onClick = { onSelectModel(model.id) })
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (index == 0 && model.isDynamic) "${model.displayName} (Naujausias)" else model.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = ForestColors.TextPrimary
                            )
                            Text(text = model.id, style = MaterialTheme.typography.bodySmall, color = ForestColors.TextSecondary)
                        }
                    }
                }
            }
        }

        // 13) Mygtukas „Tikrinti atnaujinimus“ ir versijos eilutė apačioje
        item(key = "version_footer") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCheckForUpdates,
                    enabled = !isCheckingUpdate,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = ForestColors.Mint
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = ForestColors.Mint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isCheckingUpdate) "Tikrinama…" else "Tikrinti atnaujinimus",
                        color = ForestColors.TextPrimary
                    )
                }

                updateStatusMessage?.let { status ->
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.Mint,
                        textAlign = TextAlign.Center
                    )
                }

                Text(
                    text = "Cekiukas v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    recurringDialogIsIncome?.let { isIncome ->
        AddRecurringDialog(
            isIncome = isIncome,
            onDismiss = { recurringDialogIsIncome = null },
            onSave = { title, amount, day, cat ->
                onAddRecurring(title, amount, isIncome, day, cat)
                recurringDialogIsIncome = null
            }
        )
    }

    if (showUnrecognizedDialog) {
        UnrecognizedItemsDialog(
            receipts = allReceipts,
            onAssignCategory = onFixUnrecognizedItem,
            onDismiss = { showUnrecognizedDialog = false }
        )
    }

    if (showForgetConfirm) {
        AlertDialog(
            onDismissRequest = { showForgetConfirm = false },
            title = { Text("Pamiršti visus pataisymus?") },
            text = { Text("Bus ištrintos visos ${learnedRules.size} įsimintos prekių kategorijų taisyklės. Jau išsaugoti čekiai nebus pakeisti.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onForgetAllRules()
                        showForgetConfirm = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ForestColors.Coral)
                ) {
                    Text("Pamiršti")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgetConfirm = false }) {
                    Text("Atšaukti")
                }
            }
        )
    }

    if (showBackupCreateDialog) {
        BackupCreateOptionsDialog(
            defaultFileName = defaultBackupFileName(),
            onSaveToDevice = {
                showBackupCreateDialog = false
                createBackupLauncher.launch(defaultBackupFileName())
            },
            onShare = {
                showBackupCreateDialog = false
                onShareBackup()
            },
            onDismiss = { showBackupCreateDialog = false }
        )
    }

    if (showCsvExportDialog) {
        CsvExportOptionsDialog(
            onSaveToDevice = { type ->
                showCsvExportDialog = false
                pendingCsvTypeForSaf = type
                createCsvLauncher.launch(defaultCsvFileName(type))
            },
            onShare = { type ->
                showCsvExportDialog = false
                onShareCsv(type)
            },
            onDismiss = { showCsvExportDialog = false }
        )
    }

    backupState.pendingRestoreSummary?.let { summary ->
        RestoreBackupConfirmDialog(
            summary = summary,
            onConfirm = onConfirmRestoreBackup,
            onDismiss = onDismissBackupDialogs
        )
    }

    backupState.pendingCsvTable?.let { table ->
        CsvImportMappingDialog(
            table = table,
            onImport = onExecuteCsvImport,
            onDismiss = onDismissBackupDialogs
        )
    }

    backupState.pendingForeignJsonRecords?.let { records ->
        ForeignJsonImportDialog(
            records = records,
            onConfirmImport = onExecuteForeignJsonImport,
            onDismiss = onDismissBackupDialogs
        )
    }

    backupState.errorMessage?.let { err ->
        AlertDialog(
            onDismissRequest = onDismissBackupDialogs,
            title = { Text("Kopijos / importo klaida") },
            text = { Text(err) },
            confirmButton = {
                TextButton(onClick = onDismissBackupDialogs) {
                    Text("Gerai")
                }
            }
        )
    }

    if (showStartDayPicker) {
        val currentStartDate = BudgetPeriods.startFor(LocalDate.now(), settings.periodStartDay)
        ForestDatePickerDialog(
            initialDate = currentStartDate,
            onDateSelected = { picked ->
                val day = picked.dayOfMonth.coerceIn(1, 31)
                startDayInput = day.toString()
                onPeriodStartDayChange(day)
                showStartDayPicker = false
            },
            onDismiss = { showStartDayPicker = false }
        )
    }

    if (showCreateMainCategory) {
        CategoryEditorDialog(
            title = "Nauja kategorija",
            onDismiss = { showCreateMainCategory = false },
            onSave = { name, iconKey, colorHex ->
                onAddCategory(name, iconKey, colorHex, null)
                showCreateMainCategory = false
            }
        )
    }

    createSubcategoryParent?.let { parent ->
        CategoryEditorDialog(
            title = "Nauja subkategorija (${parent.name})",
            initialIconKey = parent.iconKey,
            initialColorHex = parent.colorHex,
            showIconAndColor = false,
            onDismiss = { createSubcategoryParent = null },
            onSave = { name, iconKey, colorHex ->
                onAddCategory(name, iconKey, colorHex, parent.id)
                createSubcategoryParent = null
            }
        )
    }

    editingCategory?.let { target ->
        CategoryEditorDialog(
            title = if (target.parentId == null) "Redaguoti kategoriją" else "Redaguoti subkategoriją",
            initialName = target.name,
            initialIconKey = target.iconKey,
            initialColorHex = target.colorHex,
            showIconAndColor = target.parentId == null,
            onDismiss = { editingCategory = null },
            onSave = { newName, newIconKey, newColorHex ->
                onUpdateCategory(target, newName, newIconKey, newColorHex)
                editingCategory = null
            }
        )
    }

    deletingCategory?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingCategory = null },
            title = { Text("Ištrinti „${target.name}“?") },
            text = {
                Text(
                    if (target.parentId == null) {
                        "Visos šiai kategorijai priskirtos prekės bus saugiai perkeltos į kategoriją „Kita“."
                    } else {
                        "Visos šiai subkategorijai priskirtos prekės bus saugiai perkeltos į tėvinę kategoriją."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCategory(target)
                        deletingCategory = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ForestColors.Coral)
                ) {
                    Text("Ištrinti")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCategory = null }) {
                    Text("Atšaukti")
                }
            }
        )
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = ForestColors.Mint)
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = ForestColors.TextPrimary)
    }
}

@Composable
private fun SimpleRadioRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = title, style = MaterialTheme.typography.bodyLarge, color = ForestColors.TextPrimary)
    }
}

@Composable
private fun RadioOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = ForestColors.TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = ForestColors.TextSecondary)
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchColors: androidx.compose.material3.SwitchColors
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = ForestColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = switchColors
        )
    }
}
