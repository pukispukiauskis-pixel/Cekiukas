package lt.cekiukas.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import lt.cekiukas.app.data.backup.BackupExportService
import lt.cekiukas.app.data.backup.BackupRestoreMode
import lt.cekiukas.app.data.backup.BackupSummary
import lt.cekiukas.app.data.backup.CekiukasBackupV1
import lt.cekiukas.app.data.backup.CsvColumnMapping
import lt.cekiukas.app.data.backup.CsvExportType
import lt.cekiukas.app.data.backup.ExternalFileInspection
import lt.cekiukas.app.data.backup.ExternalImportParser
import lt.cekiukas.app.data.backup.ImportedTransactionRecord
import lt.cekiukas.app.data.backup.ParsedCsvTable
import lt.cekiukas.app.data.local.AppLanguage
import lt.cekiukas.app.data.local.AppSettings
import lt.cekiukas.app.data.local.AppThemeMode
import lt.cekiukas.app.data.local.CategoryEntity
import lt.cekiukas.app.data.local.CategoryNode
import lt.cekiukas.app.data.local.CategoryRuleEntity
import lt.cekiukas.app.data.local.GeminiModelOption
import lt.cekiukas.app.data.local.IncomeEntity
import lt.cekiukas.app.data.local.InflationItemEntity
import lt.cekiukas.app.data.local.ReceiptEntity
import lt.cekiukas.app.data.local.ReceiptItemEntity
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.local.RecurringEntryEntity
import lt.cekiukas.app.data.local.SecurePreferences
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.data.model.ProductDictionary
import lt.cekiukas.app.data.model.ProductPriceNormalizer
import lt.cekiukas.app.data.remote.ApkInstallResult
import lt.cekiukas.app.data.remote.AppReleaseInfo
import lt.cekiukas.app.data.remote.AppUpdateService
import lt.cekiukas.app.data.remote.GeminiModelsResult
import lt.cekiukas.app.data.remote.GeminiReceiptResult
import lt.cekiukas.app.data.remote.GeminiReceiptService
import lt.cekiukas.app.data.remote.ReceiptDraft
import lt.cekiukas.app.data.remote.ReceiptItemDraft
import lt.cekiukas.app.data.remote.UpdateCheckResult
import lt.cekiukas.app.data.repository.ReceiptRepository
import java.io.File
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.min
import kotlin.math.roundToInt

// ---------- Biudžeto laikotarpis (1–31 diena) ----------

object BudgetPeriods {
    fun dateFor(yearMonth: YearMonth, startDay: Int): LocalDate {
        val clamped = min(startDay.coerceIn(1, 31), yearMonth.lengthOfMonth())
        return yearMonth.atDay(clamped)
    }

    fun anchorMonthFor(date: LocalDate, startDay: Int): YearMonth {
        val currentYm = YearMonth.from(date)
        val startInCurrent = dateFor(currentYm, startDay)
        return if (!date.isBefore(startInCurrent)) currentYm else currentYm.minusMonths(1)
    }

    fun startFor(date: LocalDate, startDay: Int): LocalDate {
        val anchor = anchorMonthFor(date, startDay)
        return dateFor(anchor, startDay)
    }

    fun endFor(anchorMonth: YearMonth, startDay: Int): LocalDate {
        return dateFor(anchorMonth.plusMonths(1), startDay).minusDays(1)
    }

    fun endFor(start: LocalDate, startDay: Int): LocalDate {
        return endFor(YearMonth.from(start), startDay)
    }
}

private fun LocalDate.isWithin(start: LocalDate, end: LocalDate): Boolean =
    !isBefore(start) && !isAfter(end)

private fun parseIsoDate(iso: String, fallbackMillis: Long): LocalDate =
    runCatching { LocalDate.parse(iso) }.getOrElse {
        Instant.ofEpochMilli(fallbackMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    }

fun ReceiptWithItems.localDate(): LocalDate = parseIsoDate(receipt.dateIso, receipt.createdAt)
fun IncomeEntity.localDate(): LocalDate = parseIsoDate(dateIso, createdAt)

// ---------- UI būsenos ----------

data class SubcategorySummary(
    val name: String,
    val amount: Double,
    val itemCount: Int,
    val shareOfCategory: Float
)

data class BudgetSummary(
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val incomeInPeriod: Double,
    val carryOver: Double,
    val available: Double,
    val spent: Double,
    val remaining: Double,
    val daysLeft: Int,
    val perDay: Double,
    val hasAnyIncome: Boolean
) {
    val spentFraction: Float
        get() = when {
            available > 0.0 -> (spent / available).toFloat().coerceIn(0f, 1f)
            spent > 0.0 -> 1f
            else -> 0f
        }

    val remainingFraction: Float
        get() = if (available > 0.0) (remaining / available).toFloat().coerceIn(0f, 1f) else 0f

    companion object {
        fun empty(start: LocalDate, end: LocalDate) = BudgetSummary(
            periodStart = start,
            periodEnd = end,
            incomeInPeriod = 0.0,
            carryOver = 0.0,
            available = 0.0,
            spent = 0.0,
            remaining = 0.0,
            daysLeft = 0,
            perDay = 0.0,
            hasAnyIncome = false
        )
    }
}

sealed class TimelineEntry {
    abstract val date: LocalDate
    abstract val sortKey: Long

    data class Receipt(val data: ReceiptWithItems, override val date: LocalDate) : TimelineEntry() {
        override val sortKey: Long get() = data.receipt.createdAt
    }

    data class Income(val data: IncomeEntity, override val date: LocalDate) : TimelineEntry() {
        override val sortKey: Long get() = data.createdAt
    }
}

data class DayGroup(
    val date: LocalDate,
    val entries: List<TimelineEntry>,
    val expenseTotal: Double,
    val incomeTotal: Double
)

data class CategoryLimitAlert(
    val categoryName: String,
    val spent: Double,
    val limit: Double,
    val percent: Int
) {
    val isExceeded: Boolean get() = percent >= 100
}

data class HomeUiState(
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val budget: BudgetSummary,
    val limitAlerts: List<CategoryLimitAlert> = emptyList(),
    val dayGroups: List<DayGroup>
) {
    companion object {
        fun empty(start: LocalDate, end: LocalDate): HomeUiState =
            HomeUiState(start, end, BudgetSummary.empty(start, end), emptyList(), emptyList())
    }
}

data class ScanUiState(
    val isAnalyzing: Boolean = false,
    val stageMessage: String = "Ruošiama nuotrauka…",
    val elapsedSeconds: Int = 0,
    val errorMessage: String? = null,
    val isMissingApiKey: Boolean = false
)

data class ModelsUiState(
    val models: List<GeminiModelOption> = SecurePreferences.FALLBACK_MODELS,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val availableRelease: AppReleaseInfo? = null,
    val showDialog: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedApkFile: File? = null,
    val needsInstallPermission: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val downloadProgress: Float?
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }
}

fun ReceiptWithItems.resolvePrimaryCategory(): String {
    if (items.isEmpty()) return CategoryCatalog.KITA
    val dominant = items
        .groupBy { CategoryCatalog.normalizeCategory(it.category) }
        .maxByOrNull { (_, group) -> group.sumOf { it.price } }
        ?.key
    return dominant ?: CategoryCatalog.KITA
}

data class BackupUiState(
    val isBusy: Boolean = false,
    val pendingRestoreBackup: CekiukasBackupV1? = null,
    val pendingRestoreSummary: BackupSummary? = null,
    val pendingCsvTable: ParsedCsvTable? = null,
    val pendingForeignJsonRecords: List<ImportedTransactionRecord>? = null,
    val errorMessage: String? = null
)

class CekiukasViewModel(
    private val repository: ReceiptRepository,
    private val securePreferences: SecurePreferences,
    private val geminiReceiptService: GeminiReceiptService,
    private val appUpdateService: AppUpdateService,
    private val backupExportService: BackupExportService,
    private val externalImportParser: ExternalImportParser
) : ViewModel() {

    private val _anchorMonth = MutableStateFlow(
        BudgetPeriods.anchorMonthFor(LocalDate.now(), securePreferences.getPeriodStartDay())
    )
    private val _statsRange = MutableStateFlow(StatsRange.MONTH)
    private val _expandedCategory = MutableStateFlow<String?>(null)
    private val _selectedStore = MutableStateFlow<String?>(null)

    val settingsFlow: StateFlow<AppSettings> = securePreferences.settingsFlow

    val allReceipts: StateFlow<List<ReceiptWithItems>> = repository.observeAllReceipts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val allIncomes: StateFlow<List<IncomeEntity>> = repository.observeAllIncomes()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val recurringEntries: StateFlow<List<RecurringEntryEntity>> = repository.observeRecurringEntries()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val categoryRules: StateFlow<List<CategoryRuleEntity>> = repository.observeCategoryRules()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val categoryTree: StateFlow<List<CategoryNode>> = repository.observeCategoryTree()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val inflationItems: StateFlow<List<InflationItemEntity>> = repository.observeInflationItems()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val homeState: StateFlow<HomeUiState> = combine(
        _anchorMonth,
        settingsFlow,
        allReceipts,
        allIncomes,
        categoryTree
    ) { anchor, settings, receipts, incomes, tree ->
        buildHomeState(anchor, settings, receipts, incomes, tree)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState.empty(
            BudgetPeriods.dateFor(_anchorMonth.value, securePreferences.getPeriodStartDay()),
            BudgetPeriods.endFor(_anchorMonth.value, securePreferences.getPeriodStartDay())
        )
    )

    private data class StatsInputs(
        val anchor: YearMonth,
        val range: StatsRange,
        val settings: AppSettings,
        val expandedCat: String?,
        val selectedStore: String?
    )

    private val statsInputsFlow = combine(
        _anchorMonth,
        _statsRange,
        settingsFlow,
        _expandedCategory,
        _selectedStore
    ) { anchor, range, settings, expanded, store ->
        StatsInputs(anchor, range, settings, expanded, store)
    }

    val statisticsState: StateFlow<StatisticsUiState> = combine(
        statsInputsFlow,
        allReceipts,
        allIncomes,
        inflationItems,
        categoryTree
    ) { inputs, receipts, incomes, basketItems, _ ->
        StatisticsEngine.build(
            anchorMonth = inputs.anchor,
            range = inputs.range,
            settings = inputs.settings,
            receipts = receipts,
            incomes = incomes,
            inflationItems = basketItems,
            expandedCategory = inputs.expandedCat,
            selectedStore = inputs.selectedStore
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatisticsUiState()
    )

    private val _scanState = MutableStateFlow(ScanUiState())
    val scanState: StateFlow<ScanUiState> = _scanState.asStateFlow()

    private val _draft = MutableStateFlow<ReceiptDraft?>(null)
    val draft: StateFlow<ReceiptDraft?> = _draft.asStateFlow()

    private val _modelsState = MutableStateFlow(ModelsUiState())
    val modelsState: StateFlow<ModelsUiState> = _modelsState.asStateFlow()

    private val _updateState = MutableStateFlow(AppUpdateUiState())
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    private val _backupState = MutableStateFlow(BackupUiState())
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    val apiKeyFlow: StateFlow<String> = securePreferences.apiKeyFlow
    val modelFlow: StateFlow<String> = securePreferences.modelFlow

    init {
        viewModelScope.launch {
            repository.ensureCategoriesSeeded(securePreferences.settingsFlow.value.categoryLimits)
        }
        if (securePreferences.getApiKey().isNotBlank()) {
            refreshAvailableModels(autoSelectNewestIfNeeded = true)
        }
        // Check GitHub releases in background on startup without blocking UI
        checkForAppUpdate(silent = true)
    }

    // ---------- Dinaminių kategorijų ir subkategorijų valdymas ----------

    fun addCategory(
        name: String,
        iconKey: String,
        colorHex: Long,
        parentId: Long? = null,
        onDone: () -> Unit = {}
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addCategory(name, iconKey, colorHex, parentId)
            onDone()
        }
    }

    fun updateCategory(
        category: CategoryEntity,
        newName: String,
        newIconKey: String,
        newColorHex: Long,
        onDone: () -> Unit = {}
    ) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repository.updateCategory(category, newName, newIconKey, newColorHex)
            onDone()
        }
    }

    fun deleteCategory(category: CategoryEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCategorySafely(category)
            onDone()
        }
    }

    // ---------- Automatinis atnaujinimas iš GitHub ----------

    fun checkForAppUpdate(silent: Boolean = false, onMessage: (String) -> Unit = {}) {
        if (_updateState.value.isChecking || _updateState.value.isDownloading) return
        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    isChecking = true,
                    errorMessage = null,
                    statusMessage = if (silent) it.statusMessage else null
                )
            }
            when (val result = appUpdateService.checkForUpdate()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            availableRelease = result.release,
                            showDialog = true,
                            downloadedApkFile = null,
                            needsInstallPermission = false,
                            statusMessage = "Rasta nauja versija v${result.release.versionName}",
                            errorMessage = null
                        )
                    }
                }

                is UpdateCheckResult.UpToDate -> {
                    val msg = "Naudojate naujausią versiją (v${result.currentVersion})"
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            statusMessage = if (silent) null else msg,
                            errorMessage = null
                        )
                    }
                    if (!silent) onMessage(msg)
                }

                is UpdateCheckResult.Error -> {
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            statusMessage = if (silent) null else result.message,
                            errorMessage = if (silent) null else result.message
                        )
                    }
                    if (!silent) onMessage(result.message)
                }
            }
        }
    }

    fun startAppUpdateDownloadOrInstall() {
        val current = _updateState.value
        val release = current.availableRelease ?: return
        if (current.isDownloading) return

        // If already downloaded to cacheDir, launch installer immediately
        val existingFile = current.downloadedApkFile?.takeIf { it.exists() }
        if (existingFile != null) {
            handleApkInstall(existingFile)
            return
        }

        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    isDownloading = true,
                    downloadedBytes = 0L,
                    totalBytes = release.apkSizeBytes,
                    needsInstallPermission = false,
                    errorMessage = null
                )
            }

            var lastEmit = 0L
            val downloadResult = appUpdateService.downloadApk(release) { downloaded, total ->
                val now = System.currentTimeMillis()
                if (now - lastEmit >= 120L || downloaded == total) {
                    lastEmit = now
                    _updateState.update {
                        it.copy(downloadedBytes = downloaded, totalBytes = total)
                    }
                }
            }

            downloadResult.fold(
                onSuccess = { apkFile ->
                    _updateState.update {
                        it.copy(
                            isDownloading = false,
                            downloadedApkFile = apkFile,
                            downloadedBytes = apkFile.length(),
                            totalBytes = apkFile.length()
                        )
                    }
                    handleApkInstall(apkFile)
                },
                onFailure = { error ->
                    _updateState.update {
                        it.copy(
                            isDownloading = false,
                            errorMessage = error.localizedMessage ?: "Nepavyko parsiųsti atnaujinimo."
                        )
                    }
                }
            )
        }
    }

    private fun handleApkInstall(apkFile: File) {
        when (val result = appUpdateService.launchApkInstaller(apkFile)) {
            is ApkInstallResult.InstallerLaunched -> {
                _updateState.update {
                    it.copy(showDialog = false, needsInstallPermission = false, errorMessage = null)
                }
            }
            is ApkInstallResult.PermissionRequired -> {
                _updateState.update {
                    it.copy(needsInstallPermission = true, errorMessage = null)
                }
            }
            is ApkInstallResult.Error -> {
                _updateState.update {
                    it.copy(errorMessage = result.message)
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        if (_updateState.value.isDownloading) return
        _updateState.update { it.copy(showDialog = false, errorMessage = null) }
    }

    // ---------- Atsarginė kopija, CSV eksportas ir importas ----------

    fun defaultBackupFileName(): String = backupExportService.defaultBackupFileName()

    fun defaultCsvFileName(type: CsvExportType): String = backupExportService.defaultCsvFileName(type)

    fun saveBackupToUri(uri: Uri, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, errorMessage = null) }
            backupExportService.writeBackupToUri(uri).fold(
                onSuccess = {
                    _backupState.update { it.copy(isBusy = false) }
                    onMessage("Atsarginė kopija (.json) sėkmingai išsaugota!")
                },
                onFailure = { err ->
                    _backupState.update { it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Klaida išsaugant kopiją.") }
                }
            )
        }
    }

    fun shareBackupFile(onMessage: (String) -> Unit) {
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, errorMessage = null) }
            backupExportService.createShareableBackupFile().fold(
                onSuccess = { file ->
                    _backupState.update { it.copy(isBusy = false) }
                    backupExportService.launchShareFile(
                        file = file,
                        mimeType = "application/json",
                        chooserTitle = "Pasidalinti atsargine kopija"
                    ).onFailure { err ->
                        _backupState.update { it.copy(errorMessage = err.localizedMessage ?: "Nepavyko atidaryti bendrinimo lango.") }
                    }.onSuccess {
                        onMessage("Paruošta bendrinimui: ${file.name}")
                    }
                },
                onFailure = { err ->
                    _backupState.update { it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Klaida kuriant kopiją.") }
                }
            )
        }
    }

    fun saveCsvToUri(uri: Uri, type: CsvExportType, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, errorMessage = null) }
            backupExportService.writeCsvToUri(uri, type).fold(
                onSuccess = {
                    _backupState.update { it.copy(isBusy = false) }
                    onMessage("CSV failas (${type.title}) sėkmingai išsaugotas!")
                },
                onFailure = { err ->
                    _backupState.update { it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Klaida eksportuojant CSV.") }
                }
            )
        }
    }

    fun shareCsvFile(type: CsvExportType, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, errorMessage = null) }
            backupExportService.createShareableCsvFile(type).fold(
                onSuccess = { file ->
                    _backupState.update { it.copy(isBusy = false) }
                    backupExportService.launchShareFile(
                        file = file,
                        mimeType = "text/csv",
                        chooserTitle = "Pasidalinti CSV (Excel)"
                    ).onFailure { err ->
                        _backupState.update { it.copy(errorMessage = err.localizedMessage ?: "Nepavyko atidaryti bendrinimo lango.") }
                    }.onSuccess {
                        onMessage("Paruošta bendrinimui: ${file.name}")
                    }
                },
                onFailure = { err ->
                    _backupState.update { it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Klaida kuriant CSV.") }
                }
            )
        }
    }

    fun inspectCekiukasBackupUri(uri: Uri) {
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, errorMessage = null) }
            backupExportService.parseCekiukasBackupFromUri(uri).fold(
                onSuccess = { backup ->
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            pendingRestoreBackup = backup,
                            pendingRestoreSummary = backupExportService.summarizeBackup(backup)
                        )
                    }
                },
                onFailure = { err ->
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.localizedMessage ?: "Nepavyko nuskaityti atsarginės kopijos."
                        )
                    }
                }
            )
        }
    }

    fun confirmRestoreBackup(mode: BackupRestoreMode, onMessage: (String) -> Unit) {
        val backup = _backupState.value.pendingRestoreBackup ?: return
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, pendingRestoreBackup = null, pendingRestoreSummary = null) }
            backupExportService.restoreBackup(backup, mode).fold(
                onSuccess = { report ->
                    _backupState.update { it.copy(isBusy = false) }
                    val msg = if (mode == BackupRestoreMode.REPLACE) {
                        "Atkurta: ${report.receiptsAdded} čekiai, ${report.incomesAdded} pajamų, ${report.categoriesAffected} kat."
                    } else {
                        "Sujungta: +${report.receiptsAdded} čekių, +${report.incomesAdded} pajamų (praleista dublikatų: ${report.receiptsSkipped + report.incomesSkipped})"
                    }
                    onMessage(msg)
                },
                onFailure = { err ->
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = "Atkūrimo klaida (duomenys liko nepakitę): ${err.localizedMessage ?: "nežinoma klaida"}"
                        )
                    }
                }
            )
        }
    }

    fun inspectExternalImportUri(uri: Uri) {
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, errorMessage = null) }
            when (val inspection = externalImportParser.inspectFile(uri)) {
                is ExternalFileInspection.NativeCekiukasBackup -> {
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            pendingRestoreBackup = inspection.backup,
                            pendingRestoreSummary = inspection.summary
                        )
                    }
                }
                is ExternalFileInspection.CsvReadyForMapping -> {
                    _backupState.update {
                        it.copy(isBusy = false, pendingCsvTable = inspection.table)
                    }
                }
                is ExternalFileInspection.ForeignJsonReady -> {
                    _backupState.update {
                        it.copy(isBusy = false, pendingForeignJsonRecords = inspection.records)
                    }
                }
                is ExternalFileInspection.Unrecognized -> {
                    _backupState.update {
                        it.copy(isBusy = false, errorMessage = inspection.message)
                    }
                }
            }
        }
    }

    fun executeCsvImport(mapping: CsvColumnMapping, onMessage: (String) -> Unit) {
        val table = _backupState.value.pendingCsvTable ?: return
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, pendingCsvTable = null) }
            val (records, invalidCount) = externalImportParser.convertCsvWithMapping(table, mapping)
            if (records.isEmpty()) {
                _backupState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = "Pagal pasirinktą stulpelių susiejimą nerasta galiojančių įrašų su sumomis. Patikrinkite, ar teisingai parinktas stulpelis „Suma €“."
                    )
                }
                return@launch
            }
            externalImportParser.importRecordsMerging(records, invalidCount).fold(
                onSuccess = { report ->
                    _backupState.update { it.copy(isBusy = false) }
                    onMessage(
                        "Importuota iš CSV: +${report.receiptsAdded} išlaidų, +${report.incomesAdded} pajamų" +
                            if (report.duplicatesSkipped > 0) " (praleista dubl.: ${report.duplicatesSkipped})" else ""
                    )
                },
                onFailure = { err ->
                    _backupState.update {
                        it.copy(isBusy = false, errorMessage = "CSV importo klaida: ${err.localizedMessage ?: "nežinoma klaida"}")
                    }
                }
            )
        }
    }

    fun executeForeignJsonImport(onMessage: (String) -> Unit) {
        val records = _backupState.value.pendingForeignJsonRecords ?: return
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, pendingForeignJsonRecords = null) }
            externalImportParser.importRecordsMerging(records).fold(
                onSuccess = { report ->
                    _backupState.update { it.copy(isBusy = false) }
                    onMessage(
                        "Importuota iš JSON: +${report.receiptsAdded} išlaidų, +${report.incomesAdded} pajamų" +
                            if (report.duplicatesSkipped > 0) " (praleista dubl.: ${report.duplicatesSkipped})" else ""
                    )
                },
                onFailure = { err ->
                    _backupState.update {
                        it.copy(isBusy = false, errorMessage = "JSON importo klaida: ${err.localizedMessage ?: "nežinoma klaida"}")
                    }
                }
            )
        }
    }

    fun clearBackupDialogs() {
        _backupState.update {
            it.copy(
                pendingRestoreBackup = null,
                pendingRestoreSummary = null,
                pendingCsvTable = null,
                pendingForeignJsonRecords = null,
                errorMessage = null
            )
        }
    }

    // ---------- Laikotarpis ir Statistika ----------

    fun previousPeriod() {
        val step = when (_statsRange.value) {
            StatsRange.MONTH -> 1L
            StatsRange.THREE_MONTHS -> 3L
            StatsRange.YEAR -> 12L
            StatsRange.ALL -> 1L
        }
        _anchorMonth.update { it.minusMonths(step) }
        _expandedCategory.value = null
        _selectedStore.value = null
    }

    fun nextPeriod() {
        val step = when (_statsRange.value) {
            StatsRange.MONTH -> 1L
            StatsRange.THREE_MONTHS -> 3L
            StatsRange.YEAR -> 12L
            StatsRange.ALL -> 1L
        }
        _anchorMonth.update { it.plusMonths(step) }
        _expandedCategory.value = null
        _selectedStore.value = null
    }

    fun previousHomePeriod() {
        _anchorMonth.update { it.minusMonths(1) }
    }

    fun nextHomePeriod() {
        _anchorMonth.update { it.plusMonths(1) }
    }

    fun jumpToDate(date: LocalDate, switchOutOfAllRange: Boolean = false) {
        _anchorMonth.value = BudgetPeriods.anchorMonthFor(date, securePreferences.getPeriodStartDay())
        if (switchOutOfAllRange && _statsRange.value == StatsRange.ALL) {
            _statsRange.value = StatsRange.MONTH
        }
        _expandedCategory.value = null
        _selectedStore.value = null
    }

    // ---------- Infliacijos krepšelis ----------

    fun upsertInflationItem(
        id: Long = 0L,
        name: String,
        basePrice: Double,
        currentPrice: Double,
        monthlyQuantity: Double,
        onDone: () -> Unit = {}
    ) {
        if (name.isBlank() || basePrice < 0.0 || currentPrice < 0.0) return
        viewModelScope.launch {
            repository.upsertInflationItem(
                InflationItemEntity(
                    id = id,
                    name = name.trim(),
                    basePrice = round2(basePrice),
                    currentPrice = round2(currentPrice),
                    monthlyQuantity = monthlyQuantity.coerceAtLeast(0.01),
                    updatedAt = System.currentTimeMillis()
                )
            )
            onDone()
        }
    }

    fun deleteInflationItem(id: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteInflationItem(id)
            onDone()
        }
    }

    fun saveExpectedInflationPercent(percent: Double?, onDone: () -> Unit = {}) {
        securePreferences.saveExpectedInflationPercent(percent)
        onDone()
    }

    fun saveOfficialAnnualInflationPercent(percent: BigDecimal?, onDone: () -> Unit = {}) {
        securePreferences.saveOfficialAnnualInflationPercent(percent)
        onDone()
    }

    fun setStatsRange(range: StatsRange) {
        _statsRange.value = range
        _expandedCategory.value = null
        _selectedStore.value = null
    }

    fun toggleCategoryExpanded(categoryName: String) {
        _expandedCategory.update { current -> if (current == categoryName) null else categoryName }
    }

    fun toggleStoreSelected(storeName: String) {
        _selectedStore.update { current -> if (current == storeName) null else storeName }
    }

    private fun showPeriodContaining(date: LocalDate) {
        _anchorMonth.value = BudgetPeriods.anchorMonthFor(date, securePreferences.getPeriodStartDay())
    }

    // ---------- Nustatymai ----------

    fun setShowBasketComposition(show: Boolean) = securePreferences.setShowBasketComposition(show)
    fun setIncludeLoyaltyInSpending(include: Boolean) = securePreferences.setIncludeLoyaltyInSpending(include)
    fun setLanguage(language: AppLanguage) = securePreferences.setLanguage(language)
    fun setThemeMode(mode: AppThemeMode) = securePreferences.setThemeMode(mode)

    fun setPeriodStartDay(day: Int) {
        securePreferences.savePeriodStartDay(day)
        _anchorMonth.value = BudgetPeriods.anchorMonthFor(LocalDate.now(), securePreferences.getPeriodStartDay())
    }

    fun setNotifyMonthlyOverview(enabled: Boolean) = securePreferences.setNotifyMonthlyOverview(enabled)
    fun setNotifyLimitThreshold(enabled: Boolean) = securePreferences.setNotifyLimitThreshold(enabled)
    fun setNotifyWeeklyReminder(enabled: Boolean) = securePreferences.setNotifyWeeklyReminder(enabled)

    fun saveCategoryLimits(
        limitsById: Map<Long, Double?>,
        limitsByName: Map<String, Double>,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveCategoryMonthlyLimits(limitsById)
            securePreferences.saveCategoryLimits(limitsByName)
            onSaved()
        }
    }

    fun addRecurringEntry(
        title: String,
        amount: Double,
        isIncome: Boolean,
        dayOfMonth: Int,
        category: String,
        onDone: () -> Unit = {}
    ) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            repository.addRecurringEntry(
                RecurringEntryEntity(
                    title = title.trim().ifBlank { if (isIncome) "Pajamos" else "Mokėjimas" },
                    amount = round2(amount),
                    isIncome = isIncome,
                    dayOfMonth = dayOfMonth.coerceIn(1, 31),
                    category = CategoryCatalog.normalizeCategory(category)
                )
            )
            onDone()
        }
    }

    fun deleteRecurringEntry(id: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteRecurringEntry(id)
            onDone()
        }
    }

    fun clearAllLearnedRules(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.clearAllCategoryRules()
            onDone()
        }
    }

    fun recategorizeAllByDictionary(onResult: (Int) -> Unit) {
        viewModelScope.launch {
            val count = repository.recategorizeAllItemsByDictionary()
            onResult(count)
        }
    }

    fun fixUnrecognizedItem(itemId: Long, itemName: String, newCategory: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateSingleItemAndLearn(itemId, itemName, newCategory)
            onDone()
        }
    }

    // ---------- Lentyna (kainų kreivės) ----------

    fun togglePinnedShelfProduct(genericName: String) {
        securePreferences.togglePinnedShelfProduct(genericName)
    }

    fun updateItemGenericName(itemId: Long, newGenericName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateItemGenericName(itemId, newGenericName)
            onDone()
        }
    }

    fun updateItemsGenericName(itemIds: List<Long>, newGenericName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateItemsGenericName(itemIds, newGenericName)
            onDone()
        }
    }

    // ---------- Pajamos ----------

    fun addIncome(title: String, amount: Double, dateIso: String, onDone: () -> Unit = {}) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            val income = IncomeEntity(
                title = title.trim().ifBlank { "Pajamos" },
                amount = round2(amount),
                dateIso = dateIso.ifBlank { LocalDate.now().toString() }
            )
            repository.addIncome(income)
            val date = income.localDate()
            val startDay = securePreferences.getPeriodStartDay()
            val start = BudgetPeriods.dateFor(_anchorMonth.value, startDay)
            val end = BudgetPeriods.endFor(_anchorMonth.value, startDay)
            if (!date.isWithin(start, end)) {
                showPeriodContaining(date)
            }
            onDone()
        }
    }

    fun deleteIncome(incomeId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteIncome(incomeId)
            onDone()
        }
    }

    // ---------- Gemini modeliai ----------

    fun refreshAvailableModels(autoSelectNewestIfNeeded: Boolean = false) {
        val apiKey = securePreferences.getApiKey()
        if (apiKey.isBlank()) {
            _modelsState.update {
                it.copy(
                    isLoading = false,
                    statusMessage = null,
                    errorMessage = "Pirmiausia įveskite ir išsaugokite „Gemini API“ raktą."
                )
            }
            return
        }

        viewModelScope.launch {
            _modelsState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            when (val result = geminiReceiptService.fetchAvailableFlashModels(apiKey)) {
                is GeminiModelsResult.Success -> {
                    val fetched = result.models
                    val currentModel = securePreferences.getModel()
                    val currentStillAvailable = fetched.any { it.id == currentModel }

                    val chosenModel = if (!currentStillAvailable || (autoSelectNewestIfNeeded && currentModel.isBlank())) {
                        fetched.first().id.also { securePreferences.saveModel(it) }
                    } else {
                        currentModel
                    }

                    val note = if (!currentStillAvailable) {
                        "Rasti ${fetched.size} aktyvūs „Flash“ modeliai. Automatiškai parinktas: $chosenModel"
                    } else {
                        "Rasti ${fetched.size} aktyvūs „Flash“ modeliai iš Google API."
                    }

                    _modelsState.value = ModelsUiState(
                        models = fetched,
                        isLoading = false,
                        statusMessage = note,
                        errorMessage = null
                    )
                }

                is GeminiModelsResult.Error -> {
                    _modelsState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = null,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    // ---------- Čekiai ----------

    fun observeReceipt(receiptId: Long): Flow<ReceiptWithItems?> =
        repository.observeReceipt(receiptId)

    fun analyzeReceipt(imageUri: Uri, onReadyForReview: () -> Unit) {
        if (_scanState.value.isAnalyzing) return
        viewModelScope.launch {
            _scanState.value = ScanUiState(
                isAnalyzing = true,
                stageMessage = "Ruošiama nuotrauka…",
                elapsedSeconds = 0
            )
            val tickerJob = launch {
                while (isActive) {
                    delay(1_000L)
                    _scanState.update { current ->
                        if (current.isAnalyzing) current.copy(elapsedSeconds = current.elapsedSeconds + 1)
                        else current
                    }
                }
            }
            try {
                val result = geminiReceiptService.analyzeReceiptImage(
                    imageUri = imageUri,
                    onProgress = { stage ->
                        _scanState.update { it.copy(stageMessage = stage) }
                    }
                )
                when (result) {
                    is GeminiReceiptResult.Success -> {
                        _scanState.update { it.copy(stageMessage = "Išsaugoma…") }
                        // Apply user-learned category rules on top of Gemini results
                        val learnedRules = repository.getAllCategoryRules().associateBy { it.normalizedName }
                        val enrichedItems = result.draft.items.map { item ->
                            val learned = learnedRules[ProductDictionary.normalizeProductKey(item.name)]
                            if (learned != null) {
                                item.copy(category = learned.category, subcategory = learned.subcategory)
                            } else {
                                item
                            }
                        }
                        _draft.value = result.draft.copy(items = enrichedItems)
                        _scanState.value = ScanUiState(isAnalyzing = false)
                        onReadyForReview()
                    }
                    is GeminiReceiptResult.Error -> {
                        _scanState.value = ScanUiState(
                            isAnalyzing = false,
                            errorMessage = result.message,
                            isMissingApiKey = result.isMissingApiKey
                        )
                    }
                }
            } catch (t: Throwable) {
                _scanState.value = ScanUiState(
                    isAnalyzing = false,
                    errorMessage = "Netikėta klaida analizuojant čekį: ${t.localizedMessage ?: t.javaClass.simpleName}"
                )
            } finally {
                tickerJob.cancel()
            }
        }
    }

    fun clearScanError() {
        _scanState.update { it.copy(errorMessage = null, isMissingApiKey = false) }
    }

    fun startManualDraft() {
        _draft.value = ReceiptDraft(
            storeName = "",
            dateIso = LocalDate.now().toString(),
            totalAmount = 0.0,
            primaryCategory = CategoryCatalog.MAISTAS,
            imagePath = null,
            items = listOf(
                ReceiptItemDraft(
                    name = "",
                    price = 0.0,
                    quantity = 1.0,
                    category = CategoryCatalog.MAISTAS,
                    subcategory = CategoryCatalog.subcategoriesFor(CategoryCatalog.MAISTAS).first()
                )
            )
        )
    }

    fun editExistingReceipt(receiptWithItems: ReceiptWithItems) {
        val dominantCategory = receiptWithItems.resolvePrimaryCategory()
        _draft.value = ReceiptDraft(
            existingReceiptId = receiptWithItems.receipt.id,
            storeName = receiptWithItems.receipt.storeName,
            dateIso = receiptWithItems.receipt.dateIso,
            totalAmount = receiptWithItems.receipt.totalAmount,
            discountSaved = receiptWithItems.receipt.discountSaved,
            loyaltyUsed = receiptWithItems.receipt.loyaltyUsed,
            loyaltyEarned = receiptWithItems.receipt.loyaltyEarned,
            primaryCategory = dominantCategory,
            imagePath = receiptWithItems.receipt.imagePath,
            items = receiptWithItems.items.map { item ->
                ReceiptItemDraft(
                    name = item.name,
                    price = item.price,
                    quantity = item.quantity,
                    category = CategoryCatalog.normalizeCategory(item.category),
                    subcategory = item.subcategory,
                    genericName = item.genericName,
                    packageSize = item.packageSize,
                    baseUnit = item.baseUnit,
                    normalizedPrice = item.normalizedPrice
                )
            }
        )
    }

    fun updateDraftStoreName(name: String) {
        _draft.update { it?.copy(storeName = name) }
    }

    fun updateDraftDate(isoDate: String) {
        _draft.update { it?.copy(dateIso = isoDate) }
    }

    fun updateDraftTotal(total: Double) {
        _draft.update { it?.copy(totalAmount = round2(total.coerceAtLeast(0.0))) }
    }

    fun updateDraftDiscountSaved(amount: Double) {
        _draft.update { it?.copy(discountSaved = round2(amount.coerceAtLeast(0.0))) }
    }

    fun updateDraftLoyaltyUsed(amount: Double) {
        _draft.update { it?.copy(loyaltyUsed = round2(amount.coerceAtLeast(0.0))) }
    }

    fun updateDraftLoyaltyEarned(amount: Double) {
        _draft.update { it?.copy(loyaltyEarned = round2(amount.coerceAtLeast(0.0))) }
    }

    fun updateDraftPrimaryCategory(newCategory: String) {
        val normalized = CategoryCatalog.normalizeCategory(newCategory)
        val validSubs = CategoryCatalog.subcategoriesFor(normalized)
        val defaultSub = CategoryCatalog.defaultSubcategoryFor(normalized)

        _draft.update { current ->
            if (current == null) return@update null
            val updatedItems = current.items.map { item ->
                val keptSub = if (item.subcategory in validSubs) item.subcategory else defaultSub
                item.copy(category = normalized, subcategory = keptSub)
            }
            current.copy(primaryCategory = normalized, items = updatedItems)
        }
    }

    fun recalculateDraftTotalFromItems() {
        _draft.update { current ->
            current?.copy(totalAmount = round2(current.items.sumOf { it.price }))
        }
    }

    fun upsertDraftItem(item: ReceiptItemDraft) {
        val normalizedItem = item.copy(category = CategoryCatalog.normalizeCategory(item.category))
        val previousItem = _draft.value?.items?.firstOrNull { it.localId == normalizedItem.localId }

        // Remember user manual category correction in Category Learning
        if (previousItem != null && previousItem.category != normalizedItem.category && normalizedItem.name.isNotBlank()) {
            viewModelScope.launch {
                repository.learnCategoryRule(
                    itemName = normalizedItem.name,
                    category = normalizedItem.category,
                    subcategory = normalizedItem.subcategory
                )
            }
        }

        _draft.update { current ->
            if (current == null) return@update null
            val exists = current.items.any { it.localId == normalizedItem.localId }
            val updatedItems = if (exists) {
                current.items.map { if (it.localId == normalizedItem.localId) normalizedItem else it }
            } else {
                current.items + normalizedItem
            }
            val newPrimary = updatedItems
                .groupBy { it.category }
                .maxByOrNull { (_, group) -> group.sumOf { it.price } }
                ?.key
                ?: current.primaryCategory
            current.copy(
                items = updatedItems,
                totalAmount = round2(updatedItems.sumOf { it.price }),
                primaryCategory = newPrimary
            )
        }
    }

    fun removeDraftItem(localId: String) {
        _draft.update { current ->
            if (current == null) return@update null
            val updatedItems = current.items.filterNot { it.localId == localId }
            current.copy(items = updatedItems, totalAmount = round2(updatedItems.sumOf { it.price }))
        }
    }

    fun discardDraft() {
        _draft.value = null
    }

    fun saveDraft(onSaved: () -> Unit) {
        val current = _draft.value ?: return
        viewModelScope.launch {
            val normalizedPrimary = CategoryCatalog.normalizeCategory(current.primaryCategory)
            val storeName = current.storeName.trim().ifBlank { "Parduotuvė" }

            var cleanedItems = current.items
                .filter { it.name.isNotBlank() || it.price > 0.0 }
                .map { item ->
                    val normalizedCat = CategoryCatalog.normalizeCategory(item.category)
                    val cleanName = item.name.trim().ifBlank { "Prekė" }
                    val cleanPrice = round2(item.price.coerceAtLeast(0.0))
                    val cleanQty = if (item.quantity > 0.0) item.quantity else 1.0
                    val resolved = ProductPriceNormalizer.resolve(
                        rawName = cleanName,
                        linePrice = cleanPrice,
                        quantity = cleanQty,
                        storedGenericName = item.genericName,
                        storedPackageSize = item.packageSize,
                        storedBaseUnit = item.baseUnit,
                        storedNormalizedPrice = item.normalizedPrice
                    )
                    ReceiptItemEntity(
                        name = cleanName,
                        price = cleanPrice,
                        quantity = cleanQty,
                        category = normalizedCat,
                        subcategory = item.subcategory.trim().ifBlank {
                            CategoryCatalog.defaultSubcategoryFor(normalizedCat)
                        },
                        genericName = resolved.genericName,
                        packageSize = resolved.packageSize,
                        baseUnit = resolved.baseUnit,
                        normalizedPrice = resolved.normalizedPrice
                    )
                }

            val finalTotal = if (current.totalAmount > 0.0) {
                round2(current.totalAmount)
            } else {
                round2(cleanedItems.sumOf { it.price })
            }

            if (cleanedItems.isEmpty() && finalTotal > 0.0) {
                cleanedItems = listOf(
                    ReceiptItemEntity(
                        name = storeName,
                        price = finalTotal,
                        quantity = 1.0,
                        category = normalizedPrimary,
                        subcategory = CategoryCatalog.defaultSubcategoryFor(normalizedPrimary)
                    )
                )
            }

            val entity = ReceiptEntity(
                id = current.existingReceiptId,
                storeName = storeName,
                dateIso = current.dateIso.ifBlank { LocalDate.now().toString() },
                totalAmount = finalTotal,
                imagePath = current.imagePath,
                discountSaved = round2(current.discountSaved.coerceAtLeast(0.0)),
                loyaltyUsed = round2(current.loyaltyUsed.coerceAtLeast(0.0)),
                loyaltyEarned = round2(current.loyaltyEarned.coerceAtLeast(0.0))
            )

            repository.saveReceipt(entity, cleanedItems)

            runCatching { showPeriodContaining(LocalDate.parse(entity.dateIso)) }

            _draft.value = null
            onSaved()
        }
    }

    fun changeSavedReceiptCategory(receiptId: Long, newCategory: String, onUpdated: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateReceiptCategory(receiptId, newCategory)
            onUpdated()
        }
    }

    fun deleteReceipt(receiptId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteReceipt(receiptId)
            onDeleted()
        }
    }

    fun saveApiKey(key: String) {
        securePreferences.saveApiKey(key)
        if (key.isNotBlank()) {
            refreshAvailableModels(autoSelectNewestIfNeeded = true)
        }
    }

    fun clearApiKey() {
        securePreferences.clearApiKey()
        _modelsState.value = ModelsUiState()
    }

    fun saveModel(model: String) {
        securePreferences.saveModel(model)
    }

    // ---------- Pradžia skaičiavimai ----------

    private fun buildHomeState(
        anchor: YearMonth,
        settings: AppSettings,
        receipts: List<ReceiptWithItems>,
        incomes: List<IncomeEntity>,
        categoryTree: List<CategoryNode>
    ): HomeUiState {
        val startDay = settings.periodStartDay.coerceIn(1, 31)
        val includeLoyalty = settings.includeLoyaltyInSpending
        val start = BudgetPeriods.dateFor(anchor, startDay)
        val end = BudgetPeriods.endFor(anchor, startDay)
        val today = LocalDate.now()

        val datedReceipts = receipts.map { it to it.localDate() }
        val datedIncomes = incomes.map { it to it.localDate() }

        val spentInPeriod = datedReceipts
            .filter { (_, d) -> d.isWithin(start, end) }
            .sumOf { (r, _) -> StatisticsEngine.effectiveReceiptCost(r.receipt, includeLoyalty) }
        val spentBefore = datedReceipts
            .filter { (_, d) -> d.isBefore(start) }
            .sumOf { (r, _) -> StatisticsEngine.effectiveReceiptCost(r.receipt, includeLoyalty) }
        val incomeInPeriod = datedIncomes
            .filter { (_, d) -> d.isWithin(start, end) }
            .sumOf { (i, _) -> i.amount }
        val incomeBefore = datedIncomes
            .filter { (_, d) -> d.isBefore(start) }
            .sumOf { (i, _) -> i.amount }

        val carryOver = round2(incomeBefore - spentBefore)
        val available = round2(carryOver + incomeInPeriod)
        val remaining = round2(available - spentInPeriod)

        val daysLeft = when {
            today.isBefore(start) -> ChronoUnit.DAYS.between(start, end).toInt() + 1
            today.isAfter(end) -> 0
            else -> ChronoUnit.DAYS.between(today, end).toInt() + 1
        }
        val perDay = if (daysLeft > 0 && remaining > 0.0) round2(remaining / daysLeft) else 0.0

        val budget = BudgetSummary(
            periodStart = start,
            periodEnd = end,
            incomeInPeriod = round2(incomeInPeriod),
            carryOver = carryOver,
            available = available,
            spent = round2(spentInPeriod),
            remaining = remaining,
            daysLeft = daysLeft,
            perDay = perDay,
            hasAnyIncome = incomes.isNotEmpty()
        )

        val entries: List<TimelineEntry> =
            datedReceipts.filter { (_, d) -> d.isWithin(start, end) }
                .map { (r, d) -> TimelineEntry.Receipt(r, d) } +
                datedIncomes.filter { (_, d) -> d.isWithin(start, end) }
                    .map { (i, d) -> TimelineEntry.Income(i, d) }

        val dayGroups = entries
            .groupBy { it.date }
            .toSortedMap(compareByDescending { it })
            .map { (date, dayEntries) ->
                DayGroup(
                    date = date,
                    entries = dayEntries.sortedByDescending { it.sortKey },
                    expenseTotal = round2(
                        dayEntries.filterIsInstance<TimelineEntry.Receipt>()
                            .sumOf { StatisticsEngine.effectiveReceiptCost(it.data.receipt, includeLoyalty) }
                    ),
                    incomeTotal = round2(
                        dayEntries.filterIsInstance<TimelineEntry.Income>().sumOf { it.data.amount }
                    )
                )
            }

        val periodReceipts = datedReceipts.filter { (_, d) -> d.isWithin(start, end) }
        val spentByCategory = periodReceipts
            .flatMap { (r, _) -> r.items }
            .groupBy { CategoryCatalog.normalizeCategory(it.category) }
            .mapValues { (_, list) -> round2(list.sumOf { it.price }) }

        val effectiveLimits: Map<String, Double> = if (categoryTree.isNotEmpty()) {
            categoryTree.mapNotNull { node ->
                val lim = node.category.monthlyLimit
                if (lim != null && lim > 0.0) node.category.name to lim else null
            }.toMap()
        } else {
            settings.categoryLimits
        }

        val limitAlerts = effectiveLimits.entries
            .mapNotNull { (cat, limit) ->
                if (limit <= 0.0) return@mapNotNull null
                val spent = spentByCategory[CategoryCatalog.normalizeCategory(cat)] ?: 0.0
                val pct = ((spent / limit) * 100.0).roundToInt()
                if (pct >= 80) {
                    CategoryLimitAlert(
                        categoryName = CategoryCatalog.normalizeCategory(cat),
                        spent = spent,
                        limit = round2(limit),
                        percent = pct
                    )
                } else {
                    null
                }
            }
            .sortedByDescending { it.percent }

        return HomeUiState(
            periodStart = start,
            periodEnd = end,
            budget = budget,
            limitAlerts = limitAlerts,
            dayGroups = dayGroups
        )
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    class Factory(
        private val repository: ReceiptRepository,
        private val securePreferences: SecurePreferences,
        private val geminiReceiptService: GeminiReceiptService,
        private val appUpdateService: AppUpdateService,
        private val backupExportService: BackupExportService,
        private val externalImportParser: ExternalImportParser
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CekiukasViewModel(
                repository,
                securePreferences,
                geminiReceiptService,
                appUpdateService,
                backupExportService,
                externalImportParser
            ) as T
        }
    }
}
