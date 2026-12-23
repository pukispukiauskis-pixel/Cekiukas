package lt.cekiukas.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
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
import lt.cekiukas.app.data.backup.ParsedBackupPackage
import lt.cekiukas.app.data.backup.ParsedCsvTable
import lt.cekiukas.app.data.local.AiProvider
import lt.cekiukas.app.data.local.AppLanguage
import lt.cekiukas.app.data.local.AppSettings
import lt.cekiukas.app.data.local.AppThemeMode
import lt.cekiukas.app.data.local.CategoryEntity
import lt.cekiukas.app.data.local.CategoryNode
import lt.cekiukas.app.data.local.CategoryRuleEntity
import lt.cekiukas.app.data.local.IncomeEntity
import lt.cekiukas.app.data.local.InflationItemEntity
import lt.cekiukas.app.data.local.PendingReceiptEntity
import lt.cekiukas.app.data.local.ReceiptEntity
import lt.cekiukas.app.data.local.ReceiptItemEntity
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.local.RecurringEntryEntity
import lt.cekiukas.app.data.local.SafeVaultEntry
import lt.cekiukas.app.data.local.SecurePreferences
import lt.cekiukas.app.data.local.ShoppingListItemEntity
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.data.model.ProductDictionary
import lt.cekiukas.app.data.model.ProductPriceNormalizer
import lt.cekiukas.app.data.remote.ApkInstallResult
import lt.cekiukas.app.data.remote.AppReleaseInfo
import lt.cekiukas.app.data.remote.AppUpdateService
import lt.cekiukas.app.data.remote.GeminiFinanceAssistantService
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
import kotlin.math.abs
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
    val reservedForBills: Double = 0.0,
    val remaining: Double,
    val daysLeft: Int,
    val perDay: Double,
    val hasAnyIncome: Boolean,
    val projectedEndBalance: Double? = null,
    val runsOutDaysEarly: Int? = null
) {
    val spentFraction: Float
        get() {
            val freeBudget = (available - reservedForBills).coerceAtLeast(0.0)
            return when {
                freeBudget > 0.0 -> (spent / freeBudget).toFloat().coerceIn(0f, 1f)
                spent > 0.0 -> 1f
                else -> 0f
            }
        }

    val remainingFraction: Float
        get() {
            val freeBudget = (available - reservedForBills).coerceAtLeast(0.0)
            return if (freeBudget > 0.0) (remaining / freeBudget).toFloat().coerceIn(0f, 1f) else 0f
        }

    companion object {
        fun empty(start: LocalDate, end: LocalDate) = BudgetSummary(
            periodStart = start,
            periodEnd = end,
            incomeInPeriod = 0.0,
            carryOver = 0.0,
            available = 0.0,
            spent = 0.0,
            reservedForBills = 0.0,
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
    val stageMessage: String = "Analizuojamas čekis…",
    val elapsedSeconds: Int = 0,
    val errorMessage: String? = null,
    val isMissingApiKey: Boolean = false,
    val isNetworkError: Boolean = false,
    val lastImageUri: Uri? = null,
    val previewUri: Uri? = null,
    val isPdf: Boolean = false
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
    val pendingRestoreBackup: ParsedBackupPackage? = null,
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

    private val financeAssistantService = GeminiFinanceAssistantService(securePreferences)

    suspend fun askFinanceAssistant(
        question: String,
        financialContext: String,
        history: List<Pair<Boolean, String>>
    ): Result<String> = financeAssistantService.askQuestion(
        question = question,
        financialContext = financialContext,
        history = history
    )

    private val _anchorMonth = MutableStateFlow(
        BudgetPeriods.anchorMonthFor(LocalDate.now(), securePreferences.getPeriodStartDay())
    )
    private val _statsRange = MutableStateFlow(StatsRange.MONTH)
    private val _expandedCategory = MutableStateFlow<String?>(null)
    private val _selectedStore = MutableStateFlow<String?>(null)

    val settingsFlow: StateFlow<AppSettings> = securePreferences.settingsFlow
    val safeVaultEntries: StateFlow<List<SafeVaultEntry>> = securePreferences.safeVaultEntriesFlow

    fun lockInSafe(monthKey: String, title: String, amount: Double) {
        securePreferences.addSafeVaultEntry(monthKey = monthKey, title = title, amount = amount)
    }

    fun unlockFromSafe(entryId: String) {
        securePreferences.removeSafeVaultEntry(entryId)
    }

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

    val pendingReceipts: StateFlow<List<PendingReceiptEntity>> = repository.observePendingReceipts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val shoppingList: StateFlow<List<ShoppingListItemEntity>> = repository.observeShoppingList()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _isProcessingQueue = MutableStateFlow(false)
    val isProcessingQueue: StateFlow<Boolean> = _isProcessingQueue.asStateFlow()

    private val homeInputsFlow = combine(
        _anchorMonth,
        settingsFlow,
        recurringEntries
    ) { anchor, settings, recurring -> Triple(anchor, settings, recurring) }

    val homeState: StateFlow<HomeUiState> = combine(
        homeInputsFlow,
        allReceipts,
        allIncomes,
        categoryTree
    ) { (anchor, settings, recurring), receipts, incomes, tree ->
        buildHomeState(anchor, settings, receipts, incomes, recurring, tree)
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

    private val _updateState = MutableStateFlow(AppUpdateUiState())
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    private val _backupState = MutableStateFlow(BackupUiState())
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    val apiKeysFlow: StateFlow<Map<AiProvider, String>> = securePreferences.apiKeysFlow

    init {
        viewModelScope.launch {
            repository.ensureCategoriesSeeded(securePreferences.settingsFlow.value.categoryLimits)
            // Esamiems vartotojams, kurie jau turi čekių, automatiškai pažymime onboarding kaip baigtą
            if (!securePreferences.settingsFlow.value.hasCompletedOnboarding) {
                val existingCount = repository.getAllReceiptsOnce().size
                if (existingCount > 0) {
                    securePreferences.setHasCompletedOnboarding(true)
                }
            }
        }
        // Automatiškai atnaujiname Android darbalaukio valdiklį pasikeitus čekiams, pajamoms ar ciklo nustatymams
        viewModelScope.launch {
            combine(allReceipts, allIncomes, settingsFlow) { _, _, _ -> Unit }
                .collect {
                    backupExportService.refreshHomeWidget()
                    backupExportService.triggerNotificationCheckIfEnabled()
                }
        }
        if (securePreferences.settingsFlow.value.notificationsEnabled) {
            backupExportService.syncLocalNotifications(true)
        }
        // Check GitHub releases in background on startup without blocking UI
        checkForAppUpdate(silent = true)
    }

    fun completeOnboarding() {
        securePreferences.setHasCompletedOnboarding(true)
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
                onSuccess = { imageCount ->
                    securePreferences.recordBackupCompleted()
                    _backupState.update { it.copy(isBusy = false) }
                    val photoPart = if (imageCount > 0) " (su $imageCount nuotr.)" else ""
                    onMessage("Pilna atsarginė kopija (.zip) išsaugota$photoPart!")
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
                onSuccess = { (file, imageCount) ->
                    securePreferences.recordBackupCompleted()
                    _backupState.update { it.copy(isBusy = false) }
                    backupExportService.launchShareFile(
                        file = file,
                        mimeType = "application/zip",
                        chooserTitle = "Pasidalinti atsargine kopija (.zip)"
                    ).onFailure { err ->
                        _backupState.update { it.copy(errorMessage = err.localizedMessage ?: "Nepavyko atidaryti bendrinimo lango.") }
                    }.onSuccess {
                        val photoPart = if (imageCount > 0) " ($imageCount nuotr.)" else ""
                        onMessage("Paruošta bendrinimui: ${file.name}$photoPart")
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
            backupExportService.cleanupStagedBackup(_backupState.value.pendingRestoreBackup)
            _backupState.update { it.copy(isBusy = true, errorMessage = null, pendingRestoreBackup = null, pendingRestoreSummary = null) }
            backupExportService.parseCekiukasBackupFromUri(uri).fold(
                onSuccess = { pkg ->
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            pendingRestoreBackup = pkg,
                            pendingRestoreSummary = backupExportService.summarizeBackup(pkg)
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
        val pkg = _backupState.value.pendingRestoreBackup ?: return
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, pendingRestoreBackup = null, pendingRestoreSummary = null) }
            backupExportService.restoreBackup(pkg, mode).fold(
                onSuccess = { report ->
                    _backupState.update { it.copy(isBusy = false) }
                    val parts = buildList {
                        add("${report.receiptsAdded} ček.")
                        if (report.itemsRestored > 0) add("${report.itemsRestored} prek.")
                        if (report.imagesRestored > 0) add("${report.imagesRestored} nuotr.")
                        if (report.rulesRestored > 0) add("${report.rulesRestored} tais.")
                        if (report.incomesAdded > 0) add("${report.incomesAdded} paj.")
                        if (report.shoppingItemsAdded > 0) add("${report.shoppingItemsAdded} pirk.")
                    }
                    val prefix = if (mode == BackupRestoreMode.REPLACE) "Atkurta: " else "Sujungta: "
                    val skippedNote = if (mode == BackupRestoreMode.MERGE && (report.receiptsSkipped + report.incomesSkipped) > 0) {
                        " (praleista dubl.: ${report.receiptsSkipped + report.incomesSkipped})"
                    } else {
                        ""
                    }
                    onMessage(prefix + parts.joinToString(", ") + skippedNote)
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
            backupExportService.cleanupStagedBackup(_backupState.value.pendingRestoreBackup)
            _backupState.update { it.copy(isBusy = true, errorMessage = null, pendingRestoreBackup = null, pendingRestoreSummary = null) }
            when (val inspection = externalImportParser.inspectFile(uri)) {
                is ExternalFileInspection.NativeCekiukasBackup -> {
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            pendingRestoreBackup = inspection.backupPackage,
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
        backupExportService.cleanupStagedBackup(_backupState.value.pendingRestoreBackup)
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

    fun resetFinancialData(onMessage: (String) -> Unit) {
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, errorMessage = null) }
            backupExportService.resetFinancialData().fold(
                onSuccess = {
                    _backupState.update { it.copy(isBusy = false) }
                    onMessage("Visi čekiai, išlaidos ir pajamos ištrinti. Nustatymai išsaugoti.")
                },
                onFailure = { err ->
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = "Nepavyko išvalyti duomenų: ${err.localizedMessage ?: "nežinoma klaida"}"
                        )
                    }
                }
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

    private fun maxAllowedAnchorMonth(): YearMonth {
        val startDay = securePreferences.getPeriodStartDay()
        var maxMonth = BudgetPeriods.anchorMonthFor(LocalDate.now(), startDay)
        allReceipts.value.forEach { rwi ->
            runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrNull()?.let { d ->
                val m = BudgetPeriods.anchorMonthFor(d, startDay)
                if (m.isAfter(maxMonth)) maxMonth = m
            }
        }
        allIncomes.value.forEach { inc ->
            runCatching { LocalDate.parse(inc.dateIso) }.getOrNull()?.let { d ->
                val m = BudgetPeriods.anchorMonthFor(d, startDay)
                if (m.isAfter(maxMonth)) maxMonth = m
            }
        }
        return maxMonth
    }

    fun nextPeriod() {
        val step = when (_statsRange.value) {
            StatsRange.MONTH -> 1L
            StatsRange.THREE_MONTHS -> 3L
            StatsRange.YEAR -> 12L
            StatsRange.ALL -> 1L
        }
        val maxAllowed = maxAllowedAnchorMonth()
        _anchorMonth.update { current ->
            if (!current.isBefore(maxAllowed)) {
                current
            } else {
                val candidate = current.plusMonths(step)
                if (candidate.isAfter(maxAllowed)) maxAllowed else candidate
            }
        }
        _expandedCategory.value = null
        _selectedStore.value = null
    }

    fun previousHomePeriod() {
        _anchorMonth.update { it.minusMonths(1) }
    }

    fun nextHomePeriod() {
        val maxAllowed = maxAllowedAnchorMonth()
        _anchorMonth.update { current ->
            val candidate = current.plusMonths(1)
            if (candidate.isAfter(maxAllowed)) current else candidate
        }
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

    fun setNotificationsEnabled(enabled: Boolean) {
        securePreferences.setNotificationsEnabled(enabled)
        backupExportService.syncLocalNotifications(enabled)
    }

    fun setNotifyMonthlyOverview(enabled: Boolean) = securePreferences.setNotifyMonthlyOverview(enabled)
    fun setNotifyLimitThreshold(enabled: Boolean) = securePreferences.setNotifyLimitThreshold(enabled)
    fun setNotifyWeeklyReminder(enabled: Boolean) = securePreferences.setNotifyWeeklyReminder(enabled)
    fun setReserveRecurringBills(enabled: Boolean) = securePreferences.setReserveRecurringBills(enabled)
    fun returnDepositAmount(amount: Double) = securePreferences.subtractAccumulatedDeposit(amount)
    fun resetAccumulatedDeposit() = securePreferences.resetAccumulatedDeposit()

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

    fun learnCategoryRule(itemName: String, category: String, subcategory: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.learnCategoryRule(itemName, category, subcategory)
            onDone()
        }
    }

    fun deleteCategoryRule(normalizedName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCategoryRule(normalizedName)
            onDone()
        }
    }

    fun clearAllLearnedRules(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.clearAllCategoryRules()
            onDone()
        }
    }

    // ---------- Pirkinių sąrašas su išankstine kaina ----------

    fun addShoppingListItem(name: String, quantity: Double = 1.0) {
        val cleaned = name.trim()
        if (cleaned.isBlank()) return
        val qty = quantity.coerceAtLeast(0.1)
        val qLower = cleaned.lowercase()
        val receipts = allReceipts.value

        // Pagal paskutinius čekius randame orientacinę kainą ir pigiausią parduotuvę
        val matchedPurchases = receipts.flatMap { r ->
            r.items.mapNotNull { item ->
                val spec = item.specificName?.takeIf { it.isNotBlank() }
                    ?: ProductPriceNormalizer.inferSpecificName(item.name)
                val gen = item.genericName?.takeIf { it.isNotBlank() }
                    ?: ProductPriceNormalizer.inferGenericName(item.name)
                val hits = item.name.lowercase().contains(qLower) ||
                    spec.lowercase().contains(qLower) ||
                    gen.lowercase() == qLower
                if (!hits || item.price <= 0.0) return@mapNotNull null
                val unit = if (item.quantity > 0.0) item.price / item.quantity else item.price
                Triple(r.receipt.storeName, round2(unit), r.receipt.dateIso)
            }
        }

        val latestPrice = matchedPurchases.maxByOrNull { it.third }?.second
        val cheapest = matchedPurchases.minByOrNull { it.second }
        val estimatedUnit = latestPrice ?: cheapest?.second

        viewModelScope.launch {
            repository.addShoppingListItem(
                ShoppingListItemEntity(
                    name = cleaned,
                    quantity = qty,
                    estimatedPrice = estimatedUnit?.let { round2(it * qty) },
                    cheapestStore = cheapest?.first
                )
            )
        }
    }

    fun toggleShoppingItemChecked(id: Long, checked: Boolean) {
        viewModelScope.launch {
            repository.setShoppingItemChecked(id, checked)
        }
    }

    fun deleteShoppingListItem(id: Long) {
        viewModelScope.launch {
            repository.deleteShoppingListItem(id)
        }
    }

    fun clearCheckedShoppingItems() {
        viewModelScope.launch {
            repository.clearCheckedShoppingItems()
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

    fun updateItemSpecificName(itemId: Long, newSpecificName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateItemSpecificName(itemId, newSpecificName)
            onDone()
        }
    }

    fun updateItemsSpecificName(itemIds: List<Long>, newSpecificName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateItemsSpecificName(itemIds, newSpecificName)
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

    // ---------- Išlaida be čekio (komunalinės, kuras ir kt.) ----------

    fun addExpenseWithoutReceipt(
        title: String,
        amount: Double,
        category: String,
        subcategory: String,
        dateIso: String,
        attachmentImagePath: String?,
        onDone: () -> Unit = {}
    ) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            val cleanedTitle = title.trim().ifBlank { subcategory.ifBlank { category } }
            val cleanedDateIso = dateIso.ifBlank { LocalDate.now().toString() }
            val normalizedCat = CategoryCatalog.normalizeCategory(category)
            val normalizedSub = subcategory.trim().ifBlank { CategoryCatalog.defaultSubcategoryFor(normalizedCat) }
            val roundedAmount = round2(amount)

            val receiptEntity = ReceiptEntity(
                storeName = cleanedTitle,
                dateIso = cleanedDateIso,
                totalAmount = roundedAmount,
                imagePath = null,
                isWithoutReceipt = true,
                attachmentImagePath = attachmentImagePath
            )
            val itemEntity = ReceiptItemEntity(
                name = cleanedTitle,
                price = roundedAmount,
                quantity = 1.0,
                category = normalizedCat,
                subcategory = normalizedSub
            )
            repository.saveReceipt(receiptEntity, listOf(itemEntity))
            securePreferences.saveLastNoReceiptCategory(normalizedCat, normalizedSub)

            val parsedDate = runCatching { LocalDate.parse(cleanedDateIso) }.getOrElse { LocalDate.now() }
            val startDay = securePreferences.getPeriodStartDay()
            val start = BudgetPeriods.dateFor(_anchorMonth.value, startDay)
            val end = BudgetPeriods.endFor(_anchorMonth.value, startDay)
            if (!parsedDate.isWithin(start, end)) {
                showPeriodContaining(parsedDate)
            }
            onDone()
        }
    }

    fun setElectricityTariffZones(zones: Int) {
        securePreferences.setElectricityTariffZones(zones)
    }

    fun addUtilityBill(
        providerName: String,
        amount: Double,
        category: String,
        subcategory: String,
        dateIso: String,
        quantity: Double?,
        unit: String?,
        quantityDisplayOverride: String? = null,
        notes: String?,
        addToRecurring: Boolean,
        onDone: (addedRecurring: Boolean) -> Unit = {}
    ) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            val normalizedCat = CategoryCatalog.normalizeCategory(category)
            val normalizedSub = subcategory.trim().ifBlank { CategoryCatalog.defaultSubcategoryFor(normalizedCat) }
            val cleanedProvider = providerName.trim().ifBlank { normalizedSub.ifBlank { normalizedCat } }
            val cleanedDateIso = dateIso.ifBlank { LocalDate.now().toString() }
            val roundedAmount = round2(amount)

            val validQty = quantity?.takeIf { it > 0.0 }
            val cleanedUnit = unit?.trim()?.takeIf { it.isNotBlank() }
            val qtyUnitLabel = quantityDisplayOverride?.trim()?.takeIf { it.isNotBlank() }
                ?: validQty?.let { q ->
                    val formattedQ = lt.cekiukas.app.util.Formatters.formatQuantity(q)
                    if (cleanedUnit != null) "$formattedQ $cleanedUnit" else formattedQ
                }
            val cleanedNotes = notes?.trim()?.takeIf { it.isNotBlank() }
            val itemDescription = listOfNotNull(qtyUnitLabel, cleanedNotes)
                .joinToString(" · ")
                .ifBlank { normalizedSub.ifBlank { normalizedCat } }
            val unitPrice = if (validQty != null && validQty > 0.0) round2(roundedAmount / validQty) else null

            val receiptEntity = ReceiptEntity(
                storeName = cleanedProvider,
                dateIso = cleanedDateIso,
                totalAmount = roundedAmount,
                imagePath = null,
                isWithoutReceipt = true,
                attachmentImagePath = null
            )
            val itemEntity = ReceiptItemEntity(
                name = itemDescription,
                price = roundedAmount,
                quantity = 1.0,
                category = normalizedCat,
                subcategory = normalizedSub,
                packageSize = validQty,
                baseUnit = cleanedUnit,
                normalizedPrice = unitPrice
            )
            repository.saveReceipt(receiptEntity, listOf(itemEntity))

            val parsedDate = runCatching { LocalDate.parse(cleanedDateIso) }.getOrElse { LocalDate.now() }
            var recurringAdded = false
            if (addToRecurring) {
                val alreadyExists = recurringEntries.value.any { existing ->
                    !existing.isIncome && existing.title.trim().equals(cleanedProvider, ignoreCase = true)
                }
                if (!alreadyExists) {
                    repository.addRecurringEntry(
                        RecurringEntryEntity(
                            title = cleanedProvider,
                            amount = roundedAmount,
                            isIncome = false,
                            dayOfMonth = parsedDate.dayOfMonth.coerceIn(1, 31),
                            category = normalizedCat
                        )
                    )
                    recurringAdded = true
                }
            }

            val startDay = securePreferences.getPeriodStartDay()
            val start = BudgetPeriods.dateFor(_anchorMonth.value, startDay)
            val end = BudgetPeriods.endFor(_anchorMonth.value, startDay)
            if (!parsedDate.isWithin(start, end)) {
                showPeriodContaining(parsedDate)
            }
            onDone(recurringAdded)
        }
    }

    fun confirmRecurringExpenses(
        items: List<lt.cekiukas.app.ui.screens.RecurringConfirmItem>,
        onDone: (Int) -> Unit = {}
    ) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            var count = 0
            for (item in items) {
                val amt = round2(item.amount)
                if (amt <= 0.0) continue
                val title = item.entry.title.trim().ifBlank { item.entry.category }
                val cat = CategoryCatalog.normalizeCategory(item.entry.category)
                val sub = CategoryCatalog.defaultSubcategoryFor(cat)
                val receiptEntity = ReceiptEntity(
                    storeName = title,
                    dateIso = item.dueDateIso,
                    totalAmount = amt,
                    imagePath = null,
                    isWithoutReceipt = true
                )
                val itemEntity = ReceiptItemEntity(
                    name = title,
                    price = amt,
                    quantity = 1.0,
                    category = cat,
                    subcategory = sub
                )
                repository.saveReceipt(receiptEntity, listOf(itemEntity))
                count++
            }
            onDone(count)
        }
    }

    // ---------- Čekiai ----------

    fun observeReceipt(receiptId: Long): Flow<ReceiptWithItems?> =
        repository.observeReceipt(receiptId)

    fun analyzeReceipt(imageUri: Uri, onReadyForReview: () -> Unit) =
        analyzeReceipts(listOf(imageUri), onReadyForReview)

    fun analyzeReceipts(imageUris: List<Uri>, onReadyForReview: () -> Unit) {
        val firstUri = imageUris.firstOrNull() ?: return
        if (_scanState.value.isAnalyzing) return
        viewModelScope.launch {
            val isPdf = imageUris.size == 1 && backupExportService.isPdfUri(firstUri)
            _scanState.value = ScanUiState(
                isAnalyzing = true,
                stageMessage = "Nuskaitomas čekis…",
                elapsedSeconds = 0,
                lastImageUri = firstUri,
                previewUri = firstUri,
                isPdf = isPdf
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
                val result = geminiReceiptService.analyzeReceiptImages(
                    imageUris = imageUris,
                    onProgress = { stage ->
                        _scanState.update { it.copy(stageMessage = stage) }
                    }
                )
                when (result) {
                    is GeminiReceiptResult.Success -> {
                        // Apply user-learned category rules + 6-month +15% price spike check
                        val learnedRules = repository.getAllCategoryRules().associateBy { it.normalizedName }
                        val avgPriceByGeneric = computeSixMonthAveragePrices(allReceipts.value)
                        val enrichedItems = result.draft.items.map { item ->
                            val learned = learnedRules[ProductDictionary.normalizeProductKey(item.name)]
                            val withRule = if (learned != null) {
                                item.copy(category = learned.category, subcategory = learned.subcategory)
                            } else {
                                item
                            }
                            val resolved = ProductPriceNormalizer.resolve(
                                rawName = withRule.name,
                                linePrice = withRule.price,
                                quantity = withRule.quantity,
                                storedGenericName = withRule.genericName,
                                storedSpecificName = withRule.specificName,
                                storedPackageSize = withRule.packageSize,
                                storedBaseUnit = withRule.baseUnit,
                                storedNormalizedPrice = withRule.normalizedPrice
                            )
                            val avg = avgPriceByGeneric[resolved.specificName.lowercase()]
                                ?: avgPriceByGeneric[resolved.genericName.lowercase()]
                            val spikePct = if (avg != null && avg > 0.0) {
                                val pct = ((resolved.normalizedPrice - avg) / avg) * 100.0
                                if (pct > 15.0) pct.roundToInt() else null
                            } else null
                            withRule.copy(priceSpikePercent = spikePct)
                        }
                        _draft.value = result.draft.copy(items = enrichedItems)
                        _scanState.value = ScanUiState(isAnalyzing = false)
                        onReadyForReview()
                    }
                    is GeminiReceiptResult.Error -> {
                        _scanState.value = ScanUiState(
                            isAnalyzing = false,
                            errorMessage = result.message,
                            isMissingApiKey = result.isMissingApiKey,
                            isNetworkError = result.isNetworkError,
                            lastImageUri = firstUri
                        )
                    }
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                _scanState.value = ScanUiState(
                    isAnalyzing = false,
                    errorMessage = "Nepavyko išanalizuoti čekio: ${t.localizedMessage ?: "bandykite dar kartą"}",
                    lastImageUri = firstUri
                )
            } finally {
                tickerJob.cancel()
            }
        }
    }

    private fun computeSixMonthAveragePrices(receipts: List<ReceiptWithItems>): Map<String, Double> {
        val cutoff = LocalDate.now().minusMonths(6)
        val grouped = mutableMapOf<String, MutableList<Double>>()
        receipts.forEach { r ->
            val date = r.localDate()
            if (date.isBefore(cutoff)) return@forEach
            r.items.forEach { item ->
                if (item.name.isBlank() || item.price <= 0.0) return@forEach
                val resolved = ProductPriceNormalizer.resolve(
                    rawName = item.name,
                    linePrice = item.price,
                    quantity = item.quantity,
                    storedGenericName = item.genericName,
                    storedSpecificName = item.specificName,
                    storedPackageSize = item.packageSize,
                    storedBaseUnit = item.baseUnit,
                    storedNormalizedPrice = item.normalizedPrice
                )
                grouped.getOrPut(resolved.specificName.lowercase()) { mutableListOf() }
                    .add(resolved.normalizedPrice)
            }
        }
        return grouped.mapValues { (_, prices) -> prices.average() }
    }

    fun enqueueReceiptForLater(imageUri: Uri, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            _scanState.update { it.copy(errorMessage = null, isMissingApiKey = false, isNetworkError = false) }
            repository.enqueuePendingReceipt(imageUri).fold(
                onSuccess = { onMessage("Čekis išsaugotas į laukimo eilę") },
                onFailure = { err ->
                    onMessage("Nepavyko įdėti į eilę: ${err.localizedMessage ?: "klaida"}")
                }
            )
        }
    }

    fun enqueueLastFailedScan(onMessage: (String) -> Unit = {}) {
        val uri = _scanState.value.lastImageUri ?: return
        enqueueReceiptForLater(uri, onMessage)
    }

    fun deletePendingReceipt(entity: PendingReceiptEntity) {
        viewModelScope.launch {
            repository.deletePendingReceipt(entity)
        }
    }

    fun processPendingQueue(onDone: (String) -> Unit = {}) {
        if (_isProcessingQueue.value || _scanState.value.isAnalyzing) return
        viewModelScope.launch {
            val queue = repository.getAllPendingReceipts()
            if (queue.isEmpty()) return@launch
            _isProcessingQueue.value = true
            var successCount = 0
            var failCount = 0
            val learnedRules = repository.getAllCategoryRules().associateBy { it.normalizedName }

            try {
                for (item in queue) {
                    val file = File(item.filePath)
                    if (!file.exists()) {
                        repository.deletePendingReceipt(item)
                        continue
                    }
                    when (val result = geminiReceiptService.analyzeReceiptImage(Uri.fromFile(file))) {
                        is GeminiReceiptResult.Success -> {
                            val d = result.draft
                            val cleanedItems = d.items.map { draftItem ->
                                val learned = learnedRules[ProductDictionary.normalizeProductKey(draftItem.name)]
                                val cat = CategoryCatalog.normalizeCategory(learned?.category ?: draftItem.category)
                                val sub = learned?.subcategory ?: draftItem.subcategory.ifBlank {
                                    CategoryCatalog.defaultSubcategoryFor(cat)
                                }
                                val resolved = ProductPriceNormalizer.resolve(
                                    rawName = draftItem.name,
                                    linePrice = draftItem.price,
                                    quantity = draftItem.quantity,
                                    storedGenericName = draftItem.genericName,
                                    storedSpecificName = draftItem.specificName,
                                    storedPackageSize = draftItem.packageSize,
                                    storedBaseUnit = draftItem.baseUnit,
                                    storedNormalizedPrice = draftItem.normalizedPrice
                                )
                                ReceiptItemEntity(
                                    name = draftItem.name,
                                    price = round2(draftItem.price),
                                    quantity = draftItem.quantity,
                                    category = cat,
                                    subcategory = sub,
                                    genericName = resolved.genericName,
                                    specificName = resolved.specificName,
                                    packageSize = resolved.packageSize,
                                    baseUnit = resolved.baseUnit,
                                    normalizedPrice = resolved.normalizedPrice
                                )
                            }
                            val entity = ReceiptEntity(
                                storeName = d.storeName,
                                dateIso = d.dateIso,
                                totalAmount = round2(d.totalAmount),
                                imagePath = d.imagePath,
                                discountSaved = round2(d.discountSaved),
                                loyaltyUsed = round2(d.loyaltyUsed),
                                loyaltyEarned = round2(d.loyaltyEarned),
                                depositAmount = round2(d.depositAmount)
                            )
                            repository.saveReceipt(entity, cleanedItems)
                            if (entity.depositAmount > 0.0) {
                                securePreferences.addAccumulatedDeposit(entity.depositAmount)
                            }
                            repository.deletePendingReceipt(item)
                            successCount++
                        }
                        is GeminiReceiptResult.Error -> {
                            repository.updatePendingReceiptStatus(
                                id = item.id,
                                status = PendingReceiptEntity.STATUS_FAILED,
                                errorMessage = result.message
                            )
                            failCount++
                            if (result.isMissingApiKey || result.isNetworkError) break
                        }
                    }
                }
            } finally {
                _isProcessingQueue.value = false
                val msg = when {
                    successCount > 0 && failCount == 0 -> "Išanalizuoti ir išsaugoti čekiai: $successCount"
                    successCount > 0 && failCount > 0 -> "Išanalizuota: $successCount, nepavyko: $failCount"
                    else -> "Nepavyko išanalizuoti laukiančių čekių – patikrinkite ryšį arba DI raktą."
                }
                onDone(msg)
            }
        }
    }

    fun retryLastScan(onReadyForReview: () -> Unit) {
        val uri = _scanState.value.lastImageUri ?: return
        analyzeReceipt(uri, onReadyForReview)
    }

    fun clearScanError() {
        _scanState.update { it.copy(errorMessage = null, isMissingApiKey = false, isNetworkError = false) }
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
            depositAmount = receiptWithItems.receipt.depositAmount,
            isWarranty = receiptWithItems.receipt.isWarranty,
            warrantyMonths = receiptWithItems.receipt.warrantyMonths ?: 24,
            warrantyImagePath = receiptWithItems.receipt.warrantyImagePath,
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
                    specificName = item.specificName,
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

    fun updateDraftDepositAmount(amount: Double) {
        _draft.update { it?.copy(depositAmount = round2(amount.coerceAtLeast(0.0))) }
    }

    fun updateDraftWarranty(isWarranty: Boolean, months: Int) {
        _draft.update { it?.copy(isWarranty = isWarranty, warrantyMonths = months) }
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

    fun findDuplicateReceipt(currentDraft: ReceiptDraft? = _draft.value): ReceiptWithItems? {
        val draft = currentDraft ?: return null
        if (draft.existingReceiptId != 0L) return null
        val storeClean = draft.storeName.trim()
        if (storeClean.isBlank() || draft.totalAmount <= 0.0) return null
        val draftDate = runCatching { LocalDate.parse(draft.dateIso) }.getOrElse { LocalDate.now() }

        return allReceipts.value.firstOrNull { existing ->
            val sameStore = existing.receipt.storeName.trim().equals(storeClean, ignoreCase = true)
            val closeTotal = abs(existing.receipt.totalAmount - draft.totalAmount) <= 0.021
            val existingDate = existing.localDate()
            val closeDate = abs(ChronoUnit.DAYS.between(existingDate, draftDate)) <= 1L
            sameStore && closeTotal && closeDate
        }
    }

    fun upsertDraftItem(item: ReceiptItemDraft) {
        val normalizedItem = item.copy(category = CategoryCatalog.normalizeCategory(item.category))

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
                        storedSpecificName = item.specificName,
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
                        specificName = resolved.specificName,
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

            val warrantyPath = if (current.isWarranty) {
                current.warrantyImagePath ?: repository.copyImageToWarrantyVault(current.imagePath)
            } else {
                null
            }
            val cleanDeposit = round2(current.depositAmount.coerceAtLeast(0.0))

            val entity = ReceiptEntity(
                id = current.existingReceiptId,
                storeName = storeName,
                dateIso = current.dateIso.ifBlank { LocalDate.now().toString() },
                totalAmount = finalTotal,
                imagePath = current.imagePath,
                discountSaved = round2(current.discountSaved.coerceAtLeast(0.0)),
                loyaltyUsed = round2(current.loyaltyUsed.coerceAtLeast(0.0)),
                loyaltyEarned = round2(current.loyaltyEarned.coerceAtLeast(0.0)),
                isWarranty = current.isWarranty,
                warrantyMonths = if (current.isWarranty) current.warrantyMonths else null,
                warrantyImagePath = warrantyPath,
                depositAmount = cleanDeposit
            )

            repository.saveReceipt(entity, cleanedItems)
            if (current.existingReceiptId == 0L && cleanDeposit > 0.0) {
                securePreferences.addAccumulatedDeposit(cleanDeposit)
            }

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

    fun setAiEnabled(enabled: Boolean) {
        securePreferences.setAiEnabled(enabled)
    }

    fun setAiProvider(provider: AiProvider) {
        securePreferences.setAiProvider(provider)
    }

    fun saveApiKey(provider: AiProvider, key: String) {
        securePreferences.saveApiKey(provider, key)
    }

    fun clearApiKey(provider: AiProvider) {
        securePreferences.clearApiKey(provider)
    }

    // ---------- Pradžia skaičiavimai ----------

    private fun buildHomeState(
        anchor: YearMonth,
        settings: AppSettings,
        receipts: List<ReceiptWithItems>,
        incomes: List<IncomeEntity>,
        recurringEntries: List<RecurringEntryEntity>,
        categoryTree: List<CategoryNode>
    ): HomeUiState {
        val startDay = settings.periodStartDay.coerceIn(1, 31)
        val includeLoyalty = settings.includeLoyaltyInSpending
        val start = BudgetPeriods.dateFor(anchor, startDay)
        val end = BudgetPeriods.endFor(anchor, startDay)
        val today = LocalDate.now()

        val datedReceipts = receipts.map { it to it.localDate() }
        val datedIncomes = incomes.map { it to it.localDate() }

        val periodReceipts = datedReceipts.filter { (_, d) -> d.isWithin(start, end) }
        val spentInPeriod = periodReceipts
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

        // Fiksuotų sąskaitų rezervas (tik dar neapmokėtiems šio ciklo pasikartojantiems mokėjimams)
        val reservedForBills = if (settings.reserveRecurringBills && !today.isAfter(end)) {
            val activeBills = recurringEntries.filter { !it.isIncome && it.amount > 0.0 }
            round2(
                activeBills.filter { bill ->
                    val alreadyPaid = periodReceipts.any { (r, _) ->
                        val titleMatch = r.receipt.storeName.contains(bill.title, ignoreCase = true) ||
                            bill.title.contains(r.receipt.storeName, ignoreCase = true)
                        val amountMatch = abs(r.receipt.totalAmount - bill.amount) <= maxOf(1.0, bill.amount * 0.05)
                        titleMatch && amountMatch
                    }
                    !alreadyPaid
                }.sumOf { it.amount }
            )
        } else {
            0.0
        }

        val carryOver = round2(incomeBefore - spentBefore)
        val available = round2(carryOver + incomeInPeriod)
        val freeBudget = round2(available - reservedForBills)
        val remaining = round2(freeBudget - spentInPeriod)

        val daysLeft = when {
            today.isBefore(start) -> ChronoUnit.DAYS.between(start, end).toInt() + 1
            today.isAfter(end) -> 0
            else -> ChronoUnit.DAYS.between(today, end).toInt() + 1
        }
        val perDay = if (daysLeft > 0 && remaining > 0.0) round2(remaining / daysLeft) else 0.0

        // Ciklo pabaigos prognozė pagal dabartinį išlaidų tempą
        var projectedEndBalance: Double? = null
        var runsOutDaysEarly: Int? = null
        if (incomes.isNotEmpty() && spentInPeriod > 0.0 && !today.isBefore(start) && !today.isAfter(end)) {
            val totalDays = (ChronoUnit.DAYS.between(start, end).toInt() + 1).coerceAtLeast(1)
            val elapsedDays = (ChronoUnit.DAYS.between(start, today).toInt() + 1).coerceIn(1, totalDays)
            val dailyBurn = spentInPeriod / elapsedDays.toDouble()
            val projectedTotalSpent = dailyBurn * totalDays
            val projectedEnd = round2(freeBudget - projectedTotalSpent)
            projectedEndBalance = projectedEnd
            if (projectedEnd < 0.0 && dailyBurn > 0.0 && freeBudget > 0.0) {
                val daysItLasts = (freeBudget / dailyBurn).toInt().coerceIn(0, totalDays)
                val early = (totalDays - daysItLasts).coerceAtLeast(1)
                runsOutDaysEarly = early
            }
        }

        val budget = BudgetSummary(
            periodStart = start,
            periodEnd = end,
            incomeInPeriod = round2(incomeInPeriod),
            carryOver = carryOver,
            available = available,
            spent = round2(spentInPeriod),
            reservedForBills = reservedForBills,
            remaining = remaining,
            daysLeft = daysLeft,
            perDay = perDay,
            hasAnyIncome = incomes.isNotEmpty(),
            projectedEndBalance = projectedEndBalance,
            runsOutDaysEarly = runsOutDaysEarly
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
