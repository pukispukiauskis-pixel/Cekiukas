package lt.cekiukas.app.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import lt.cekiukas.app.data.local.AiProvider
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
import lt.cekiukas.app.ui.components.AutoResizeAmountText
import lt.cekiukas.app.ui.components.ForestCard
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.components.ScreenHeader
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings
import lt.cekiukas.app.util.Formatters
import java.math.BigDecimal
import java.time.LocalDate

private enum class SettingsSection {
    APPEARANCE_LANGUAGE,
    BUDGET_CALC,
    MONTHLY_LIMITS,
    CATEGORIES,
    RECURRING,
    NOTIFICATIONS,
    LEARNING_DICTIONARY,
    INFLATION,
    BACKUP_EXPORT,
    AI_GEMINI
}

/** „Daugiau“ skiltis – kompaktiškos išskleidžiamos nustatymų kortelės (akordeonas). */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    apiKeysByProvider: Map<AiProvider, String>,
    recurringEntries: List<RecurringEntryEntity>,
    learnedRules: List<CategoryRuleEntity>,
    categoryTree: List<CategoryNode>,
    allReceipts: List<ReceiptWithItems>,
    onShowBasketChange: (Boolean) -> Unit,
    onIncludeLoyaltyChange: (Boolean) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onPeriodStartDayChange: (Int) -> Unit,
    onReserveRecurringChange: (Boolean) -> Unit,
    onNotificationsEnabledChange: (Boolean) -> Unit = {},
    onNotifyMonthlyChange: (Boolean) -> Unit,
    onNotifyLimitChange: (Boolean) -> Unit,
    onNotifyWeeklyChange: (Boolean) -> Unit,
    onAddRecurring: (title: String, amount: Double, isIncome: Boolean, day: Int, category: String) -> Unit,
    onDeleteRecurring: (Long) -> Unit,
    onAddCategory: (name: String, iconKey: String, colorHex: Long, parentId: Long?) -> Unit,
    onUpdateCategory: (category: CategoryEntity, newName: String, newIconKey: String, newColorHex: Long) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onSaveCategoryLimits: (limitsById: Map<Long, Double?>, limitsByName: Map<String, Double>) -> Unit,
    onDeleteCategoryRule: (normalizedName: String) -> Unit = {},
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
    onResetFinancialData: () -> Unit = {},
    onSaveOfficialInflation: (BigDecimal?) -> Unit,
    onAiEnabledChange: (Boolean) -> Unit,
    onAiProviderChange: (AiProvider) -> Unit,
    onSaveApiKey: (AiProvider, String) -> Unit,
    onClearApiKey: (AiProvider) -> Unit,
    isCheckingUpdate: Boolean,
    updateStatusMessage: String?,
    onCheckForUpdates: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationsEnabledChange(granted)
    }

    fun toggleMasterNotifications(enable: Boolean) {
        if (!enable) {
            onNotificationsEnabledChange(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onNotificationsEnabledChange(true)
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            onNotificationsEnabledChange(true)
        }
    }

    // Akordeono būsena: pradžioje visos kortelės suskleistos (null)
    var expandedSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }

    fun toggleSection(section: SettingsSection) {
        expandedSection = if (expandedSection == section) null else section
    }

    val activeProvider = settings.aiProvider
    val activeSavedKey = apiKeysByProvider[activeProvider].orEmpty()
    var keyInput by remember(activeProvider, activeSavedKey) { mutableStateOf(activeSavedKey) }
    var showKey by remember(activeProvider) { mutableStateOf(false) }
    var savedKeyBanner by remember(activeProvider) { mutableStateOf(false) }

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

    val configuredLimitsCount = remember(categoryTree, settings.categoryLimits) {
        categoryTree.count { node ->
            val lim = node.category.monthlyLimit ?: settings.categoryLimits[node.category.name]
            lim != null && lim > 0.0
        }
    }

    val enabledNotificationsCount = listOf(
        settings.notifyMonthlyOverview,
        settings.notifyLimitThreshold,
        settings.notifyWeeklyReminder
    ).count { it }

    val unrecognizedCount = remember(allReceipts) {
        allReceipts.flatMap { r ->
            r.items.filter { item ->
                val cat = CategoryCatalog.normalizeCategory(item.category)
                cat == CategoryCatalog.KITA || ProductDictionary.lookup(item.name) == null
            }
        }.distinctBy { it.id }.size
    }

    var expandedCategoryId by remember { mutableStateOf<Long?>(null) }
    var showCreateMainCategory by remember { mutableStateOf(false) }
    var createSubcategoryParent by remember { mutableStateOf<CategoryEntity?>(null) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var deletingCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    var recurringDialogIsIncome by remember { mutableStateOf<Boolean?>(null) }
    var showUnrecognizedDialog by remember { mutableStateOf(false) }
    var showForgetConfirm by remember { mutableStateOf(false) }
    var showStartDayPicker by remember { mutableStateOf(false) }

    var showBackupCreateDialog by remember { mutableStateOf(false) }
    var showCsvExportDialog by remember { mutableStateOf(false) }
    var showResetFinancialConfirm by remember { mutableStateOf(false) }
    var pendingCsvTypeForSaf by remember { mutableStateOf(CsvExportType.EXPENSES_AND_INCOMES) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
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
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Atgal",
                            tint = ForestColors.TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                ScreenHeader(title = strings.settingsTitle)
            }
        }

        // 1) Išvaizda ir kalba
        item(key = "sec_appearance") {
            CollapsibleSettingsCard(
                icon = Icons.Default.Palette,
                title = strings.secAppearanceTitle,
                summary = "${strings.languageLabel(settings.language)} · ${strings.themeLabel(settings.themeMode)}",
                expanded = expandedSection == SettingsSection.APPEARANCE_LANGUAGE,
                onToggle = { toggleSection(SettingsSection.APPEARANCE_LANGUAGE) }
            ) {
                SettingsSwitchRow(
                    title = strings.showBasketSwitch,
                    checked = settings.showBasketComposition,
                    onCheckedChange = onShowBasketChange,
                    switchColors = mintSwitchColors
                )
                HorizontalDivider(color = ForestColors.CardBorder, modifier = Modifier.padding(vertical = 8.dp))

                Text(
                    text = strings.languageHeading,
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                AppLanguage.entries.forEach { lang ->
                    SimpleRadioRow(
                        title = strings.languageLabel(lang),
                        selected = settings.language == lang,
                        onClick = { onLanguageChange(lang) }
                    )
                }

                HorizontalDivider(color = ForestColors.CardBorder, modifier = Modifier.padding(vertical = 8.dp))

                Text(
                    text = strings.themeHeading,
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                AppThemeMode.entries.forEach { mode ->
                    SimpleRadioRow(
                        title = strings.themeLabel(mode),
                        selected = settings.themeMode == mode,
                        onClick = { onThemeModeChange(mode) }
                    )
                }
            }
        }

        // 2) Biudžetas ir skaičiavimas
        item(key = "sec_budget") {
            val calcLabel = if (settings.includeLoyaltyInSpending) strings.includingLoyalty else strings.paidMoneyOnly
            val parsedDay = startDayInput.toIntOrNull()?.coerceIn(1, 31) ?: settings.periodStartDay
            val previewAnchor = BudgetPeriods.anchorMonthFor(LocalDate.now(), parsedDay)
            val previewStart = BudgetPeriods.dateFor(previewAnchor, parsedDay)
            val previewEnd = BudgetPeriods.endFor(previewAnchor, parsedDay)
            val daySummary = listOf(
                strings.startDaySummaryPrefix,
                settings.periodStartDay.toString(),
                strings.startDaySummarySuffix
            ).filter { it.isNotBlank() }.joinToString(" ")

            CollapsibleSettingsCard(
                icon = Icons.Default.Calculate,
                title = strings.secBudgetTitle,
                summary = "$daySummary · $calcLabel",
                expanded = expandedSection == SettingsSection.BUDGET_CALC,
                onToggle = { toggleSection(SettingsSection.BUDGET_CALC) }
            ) {
                Text(
                    text = strings.periodStartDayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.periodStartDayDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = startDayInput,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(2)
                        startDayInput = digits
                        digits.toIntOrNull()?.let { d ->
                            if (d in 1..31) onPeriodStartDayChange(d)
                        }
                    },
                    label = { Text(strings.dayInputLabel) },
                    trailingIcon = {
                        IconButton(onClick = { showStartDayPicker = true }) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = strings.select,
                                tint = ForestColors.Mint
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${strings.nowPrefix} ${Formatters.formatPeriodLt(previewStart, previewEnd)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ForestColors.Mint,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showStartDayPicker = true }
                        .padding(vertical = 2.dp)
                )

                HorizontalDivider(color = ForestColors.CardBorder, modifier = Modifier.padding(vertical = 12.dp))

                Text(
                    text = strings.spendingCalcTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.spendingCalcDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                RadioOptionRow(
                    title = strings.paidMoneyOnly,
                    subtitle = strings.paidMoneyDesc,
                    selected = !settings.includeLoyaltyInSpending,
                    onClick = { onIncludeLoyaltyChange(false) }
                )
                RadioOptionRow(
                    title = strings.includingLoyalty,
                    subtitle = strings.includingLoyaltyDesc,
                    selected = settings.includeLoyaltyInSpending,
                    onClick = { onIncludeLoyaltyChange(true) }
                )

                HorizontalDivider(color = ForestColors.CardBorder, modifier = Modifier.padding(vertical = 8.dp))

                SettingsSwitchRow(
                    title = "Rezervuoti pasikartojančioms sąskaitoms",
                    checked = settings.reserveRecurringBills,
                    onCheckedChange = onReserveRecurringChange,
                    switchColors = mintSwitchColors
                )
            }
        }

        // 3) Mėnesio limitai
        item(key = "sec_limits") {
            CollapsibleSettingsCard(
                icon = Icons.Default.Tune,
                title = strings.secLimitsTitle,
                summary = "${strings.limitsSummaryPrefix} $configuredLimitsCount ${strings.limitsOfWord} ${categoryTree.size} ${strings.limitsCatSuffix}",
                expanded = expandedSection == SettingsSection.MONTHLY_LIMITS,
                onToggle = { toggleSection(SettingsSection.MONTHLY_LIMITS) }
            ) {
                Text(
                    text = "Pasiekus 80 % arba 100 % kategorijos mėnesio limito, pagrindiniame ekrane parodysime įspėjimą.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    categoryTree.forEach { node ->
                        val cat = node.category
                        val catColor = Color(cat.colorHex)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = CategoryCatalog.iconForKey(cat.iconKey),
                                    contentDescription = cat.name,
                                    tint = catColor,
                                    modifier = Modifier.size(19.dp)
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
                                modifier = Modifier.width(110.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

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
                        .height(50.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.saveLimitsBtn, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 4) Kategorijos ir subkategorijos
        item(key = "sec_categories") {
            CollapsibleSettingsCard(
                icon = Icons.Default.Category,
                title = strings.secCategoriesTitle,
                summary = "${categoryTree.size} ${strings.categoriesCountSuffix}",
                expanded = expandedSection == SettingsSection.CATEGORIES,
                onToggle = { toggleSection(SettingsSection.CATEGORIES) }
            ) {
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
                    Text(strings.newCategoryBtn.removePrefix("+ "), color = ForestColors.Mint, fontWeight = FontWeight.SemiBold)
                }

                if (categoryTree.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = ForestColors.CardBorder)

                    categoryTree.forEachIndexed { idx, node ->
                        val cat = node.category
                        val isCatExpanded = expandedCategoryId == cat.id
                        val catColor = Color(cat.colorHex)

                        if (idx > 0) HorizontalDivider(color = ForestColors.CardBorder)

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedCategoryId = if (isCatExpanded) null else cat.id
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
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
                                    imageVector = if (isCatExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (isCatExpanded) "Suskleisti" else "Išskleisti",
                                    tint = ForestColors.TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            AnimatedVisibility(
                                visible = isCatExpanded,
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

        // 5) Pasikartojantys mokėjimai
        item(key = "sec_recurring") {
            CollapsibleSettingsCard(
                icon = Icons.Default.Repeat,
                title = strings.secRecurringTitle,
                summary = "${recurringEntries.size} ${strings.recurringActiveSuffix}",
                expanded = expandedSection == SettingsSection.RECURRING,
                onToggle = { toggleSection(SettingsSection.RECURRING) }
            ) {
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
                        Text(strings.addPaymentBtn.removePrefix("+ "))
                    }
                    OutlinedButton(
                        onClick = { recurringDialogIsIncome = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.addIncomeBtn.removePrefix("+ "))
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
                                    color = ForestColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoResizeAmountText(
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

        // 6) Pranešimai
        item(key = "sec_notifications") {
            CollapsibleSettingsCard(
                icon = Icons.Default.Notifications,
                title = strings.secNotificationsTitle,
                summary = if (settings.notificationsEnabled) {
                    "Įjungta (garantijos ir 85 % biudžetas)"
                } else {
                    "Išjungta"
                },
                expanded = expandedSection == SettingsSection.NOTIFICATIONS,
                onToggle = { toggleSection(SettingsSection.NOTIFICATIONS) }
            ) {
                SettingsSwitchRow(
                    title = "Pranešimai (garantijos ir biudžetas)",
                    checked = settings.notificationsEnabled,
                    onCheckedChange = ::toggleMasterNotifications,
                    switchColors = mintSwitchColors
                )
                Text(
                    text = "Lokalūs priminimai likus 14 d. iki garantijos pabaigos ir pirmą kartą pasiekus 85 % mėnesio biudžeto (be jokių serverių).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                HorizontalDivider(color = ForestColors.CardBorder, modifier = Modifier.padding(vertical = 8.dp))
                SettingsSwitchRow(
                    title = strings.notifMonthly,
                    checked = settings.notifyMonthlyOverview,
                    onCheckedChange = onNotifyMonthlyChange,
                    switchColors = mintSwitchColors
                )
                HorizontalDivider(color = ForestColors.CardBorder)
                SettingsSwitchRow(
                    title = strings.notifLimit,
                    checked = settings.notifyLimitThreshold,
                    onCheckedChange = onNotifyLimitChange,
                    switchColors = mintSwitchColors
                )
                HorizontalDivider(color = ForestColors.CardBorder)
                SettingsSwitchRow(
                    title = strings.notifWeekly,
                    checked = settings.notifyWeeklyReminder,
                    onCheckedChange = onNotifyWeeklyChange,
                    switchColors = mintSwitchColors
                )
            }
        }

        // 7) Kategorijų mokymasis ir žodynas
        item(key = "sec_learning") {
            CollapsibleSettingsCard(
                icon = Icons.Default.Psychology,
                title = strings.secLearningTitle,
                summary = "${strings.learnedPrefix} ${learnedRules.size} · ${strings.unrecognizedPrefix} $unrecognizedCount",
                expanded = expandedSection == SettingsSection.LEARNING_DICTIONARY,
                onToggle = { toggleSection(SettingsSection.LEARNING_DICTIONARY) }
            ) {
                Text(
                    text = "Kategorijų mokymasis",
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Rankiniai kategorijų pakeitimai įsimenami ir automatiškai pritaikomi naujiems čekiams.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Įsimintų prekių: ${learnedRules.size}",
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestColors.Mint
                )
                if (learnedRules.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    learnedRules.forEachIndexed { idx, rule ->
                        if (idx > 0) HorizontalDivider(color = ForestColors.CardBorder)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.originalName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ForestColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (rule.subcategory.isNotBlank() && rule.subcategory != rule.category) {
                                        "${rule.category} · ${rule.subcategory}"
                                    } else {
                                        rule.category
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ForestColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onDeleteCategoryRule(rule.normalizedName) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Ištrinti taisyklę",
                                    tint = ForestColors.Coral,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showForgetConfirm = true },
                    enabled = learnedRules.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.forgetAllBtn)
                }

                HorizontalDivider(color = ForestColors.CardBorder, modifier = Modifier.padding(vertical = 12.dp))

                Text(
                    text = strings.secLearningTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Perskirstykite visas išsaugotas prekes pagal lietuvišką žodyną ir savo pataisymus arba peržiūrėkite neatpažintas prekes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRecategorizeAll,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.recategorizeBtn)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showUnrecognizedDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("${strings.unrecognizedBtn} ($unrecognizedCount)")
                }
            }
        }

        // 8) Mano infliacija
        item(key = "sec_inflation") {
            val inflationSummary = settings.officialAnnualInflationPercent?.let {
                "${strings.inflationOfficialPrefix} ${Formatters.formatCleanPercentLt(it)} %"
            } ?: strings.inflationNotSet

            CollapsibleSettingsCard(
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                title = strings.secInflationTitle,
                summary = inflationSummary,
                expanded = expandedSection == SettingsSection.INFLATION,
                onToggle = { toggleSection(SettingsSection.INFLATION) }
            ) {
                Text(
                    text = strings.inflationSettingsDesc,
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
                        label = { Text(strings.officialInflationLabel) },
                        placeholder = { Text("4,8") },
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
                            text = strings.save,
                            color = ForestColors.Mint,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 9) Atsarginė kopija ir eksportas
        item(key = "sec_backup") {
            CollapsibleSettingsCard(
                icon = Icons.Default.CloudDownload,
                title = strings.secBackupTitle,
                summary = strings.backupSummary,
                expanded = expandedSection == SettingsSection.BACKUP_EXPORT,
                onToggle = { toggleSection(SettingsSection.BACKUP_EXPORT) }
            ) {
                Text(
                    text = strings.backupDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))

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
                        Text(strings.createBackupBtn, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            openBackupLauncher.launch(
                                arrayOf(
                                    "application/zip",
                                    "application/x-zip-compressed",
                                    "application/json",
                                    "application/octet-stream",
                                    "text/plain",
                                    "*/*"
                                )
                            )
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
                        Text(strings.restoreBackupBtn, color = ForestColors.TextPrimary)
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
                        Text(strings.exportCsvBtn, color = ForestColors.TextPrimary)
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
                        Text(strings.importExternalBtn, color = ForestColors.TextPrimary)
                    }

                    HorizontalDivider(
                        color = ForestColors.CardBorder,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )

                    OutlinedButton(
                        onClick = { showResetFinancialConfirm = true },
                        enabled = !backupState.isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ForestColors.Coral),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ForestColors.Coral.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.DeleteForever,
                            contentDescription = null,
                            tint = ForestColors.Coral,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Išvalyti visus čekius ir pajamas (Reset)",
                            color = ForestColors.Coral,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 10) Dirbtinis intelektas (Naudoti AI + Gemini / ChatGPT / Claude + aktyvaus tiekėjo API raktas)
        item(key = "sec_ai") {
            val aiSummary = when {
                !settings.aiEnabled -> "Offline OCR režimas"
                activeSavedKey.isNotBlank() -> "${activeProvider.label} · ${strings.aiEnabled}"
                else -> "${activeProvider.label} · Offline atsarginis"
            }
            val providerKeyTitle = when (activeProvider) {
                AiProvider.GEMINI -> strings.geminiKeyTitle
                AiProvider.CHATGPT -> strings.openaiKeyTitle
                AiProvider.CLAUDE -> strings.claudeKeyTitle
            }
            val providerKeyPlaceholder = when (activeProvider) {
                AiProvider.GEMINI -> "AIzaSy..."
                AiProvider.CHATGPT -> "sk-..."
                AiProvider.CLAUDE -> "sk-ant-..."
            }

            CollapsibleSettingsCard(
                icon = Icons.Default.SmartToy,
                title = strings.secAiTitle,
                summary = aiSummary,
                expanded = expandedSection == SettingsSection.AI_GEMINI,
                onToggle = { toggleSection(SettingsSection.AI_GEMINI) }
            ) {
                SettingsSwitchRow(
                    title = strings.useAiSwitch,
                    checked = settings.aiEnabled,
                    onCheckedChange = onAiEnabledChange,
                    switchColors = mintSwitchColors
                )
                Text(
                    text = if (settings.aiEnabled) {
                        "3 pakopų apsauga: Pagrindinis DI → Atsarginis DI (jei įvestas raktas) → 100 % autonominis Offline ML Kit OCR."
                    } else {
                        "Įjungtas Offline režimas: čekiai skanuojami tiesiogiai telefone su ML Kit OCR be interneto."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )

                HorizontalDivider(color = ForestColors.CardBorder, modifier = Modifier.padding(vertical = 8.dp))

                Text(
                    text = strings.aiProviderHeading,
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                val pillShape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(pillShape)
                        .background(ForestColors.Background)
                        .border(1.dp, ForestColors.CardBorder, pillShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AiProvider.entries.forEach { provider ->
                        val selected = activeProvider == provider
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) ForestColors.Mint else Color.Transparent)
                                .clickable { onAiProviderChange(provider) }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = provider.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) ForestColors.OnAccent else ForestColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = providerKeyTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.geminiKeyDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = {
                        keyInput = it
                        savedKeyBanner = false
                    },
                    label = { Text(providerKeyTitle) },
                    placeholder = { Text(providerKeyPlaceholder) },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            onSaveApiKey(activeProvider, keyInput)
                            savedKeyBanner = true
                        },
                        enabled = keyInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestColors.Mint,
                            contentColor = ForestColors.OnAccent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.save, fontWeight = FontWeight.Bold)
                    }
                    if (activeSavedKey.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                onClearApiKey(activeProvider)
                                keyInput = ""
                                savedKeyBanner = false
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.delete)
                        }
                    }
                }
                if (savedKeyBanner || activeSavedKey.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = ForestColors.Mint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.keyConfigured,
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.Mint
                        )
                    }
                }

                HorizontalDivider(color = ForestColors.CardBorder, modifier = Modifier.padding(vertical = 10.dp))

                val avgSpeedStr = String.format(
                    java.util.Locale.forLanguageTag("lt-LT"),
                    "%.1f",
                    settings.aiAverageScanSeconds
                )
                Text(
                    text = "Šį mėnesį nuskenuota: ${settings.aiMonthlyScanCount} · Vid. greitis: $avgSpeedStr s",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
            }
        }

        // Apačioje (visada matoma neišskleidus): „Tikrinti atnaujinimus“ ir versijos eilutė
        item(key = "version_footer") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 12.dp),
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
                        text = if (isCheckingUpdate) strings.checkingUpdates else strings.checkUpdatesBtn,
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
                    text = "Čekiukas v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    // ---------- Dialogai ----------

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

    if (showResetFinancialConfirm) {
        AlertDialog(
            onDismissRequest = { showResetFinancialConfirm = false },
            containerColor = ForestColors.Card,
            title = {
                Text(
                    text = "Išvalyti finansinius duomenis?",
                    color = ForestColors.Coral,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Bus ištrinta:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ForestColors.Coral
                    )
                    Text(
                        text = "• Visi čekiai, prekės ir išlaidos be čekio\n" +
                            "• Visi pajamų įrašai ir offline čekių eilė\n" +
                            "• Prisegtos čekių, garantijų ir išlaidų nuotraukos\n" +
                            "• Sukauptos taros likutis (nustatomas į 0,00 €)",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextPrimary
                    )
                    Text(
                        text = "Liks nepaliesta:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ForestColors.Mint
                    )
                    Text(
                        text = "• Visi API raktai (Gemini, ChatGPT, Claude) ir DI tiekėjas\n" +
                            "• Tema, kalba, biudžeto ir ciklo nustatymai\n" +
                            "• Kategorijos, subkategorijos ir „Prisiminti visada“ taisyklės",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetFinancialConfirm = false
                        onResetFinancialData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestColors.Coral,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Taip, ištrinti viską", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetFinancialConfirm = false }) {
                    Text(strings.cancel)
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

/**
 * Kompaktiška tamsiai žalios temos (#1A241E, 18dp, #26352C) išskleidžiama akordeono kortelė.
 */
@Composable
private fun CollapsibleSettingsCard(
    icon: ImageVector,
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "accordionArrowRotation"
    )
    val arrowTint by animateColorAsState(
        targetValue = if (expanded) ForestColors.Mint else ForestColors.TextSecondary,
        label = "accordionArrowTint"
    )

    ForestCard(contentPadding = PaddingValues(0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ForestColors.Mint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ForestColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Suskleisti" else "Išskleisti",
                tint = arrowTint,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer { rotationZ = arrowRotation }
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            ) {
                HorizontalDivider(color = ForestColors.CardBorder)
                Spacer(modifier = Modifier.height(12.dp))
                content()
            }
        }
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
