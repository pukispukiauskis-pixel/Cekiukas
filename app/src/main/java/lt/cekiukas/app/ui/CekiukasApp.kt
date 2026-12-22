package lt.cekiukas.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import lt.cekiukas.app.widget.CekiukasAppWidgetProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import lt.cekiukas.app.ui.components.AnalyzingOverlay
import lt.cekiukas.app.ui.components.AppUpdateDialog
import lt.cekiukas.app.ui.components.BottomTab
import lt.cekiukas.app.ui.components.EmeraldAuroraBackground
import lt.cekiukas.app.ui.components.EmeraldFloatingBottomBar
import lt.cekiukas.app.ui.components.LocalParallaxTilt
import lt.cekiukas.app.ui.components.ScanErrorDialog
import lt.cekiukas.app.ui.components.rememberParallaxTiltState
import lt.cekiukas.app.ui.screens.HomeScreen
import lt.cekiukas.app.ui.screens.MoneyScreen
import lt.cekiukas.app.ui.screens.OnboardingScreen
import lt.cekiukas.app.ui.screens.ReceiptDetailScreen
import lt.cekiukas.app.ui.screens.ReceiptsScreen
import lt.cekiukas.app.ui.screens.ReviewReceiptScreen
import lt.cekiukas.app.ui.screens.ScanScreen
import lt.cekiukas.app.ui.screens.SettingsScreen
import lt.cekiukas.app.ui.screens.ShelfScreen
import lt.cekiukas.app.ui.screens.UtilityBillScreen
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings

private object Routes {
    const val HOME = "home"
    const val RECEIPTS = "receipts"
    const val SHELF = "shelf"
    const val MONEY = "money"
    const val MORE = "more"
    const val SCAN = "scan"
    const val REVIEW = "review"
    const val UTILITY_BILL = "utility_bill"
    const val DETAIL = "detail/{receiptId}"

    fun detail(receiptId: Long) = "detail/$receiptId"
}

private val topLevelRoutes = setOf(Routes.HOME, Routes.RECEIPTS, Routes.SHELF, Routes.MONEY)

@Composable
fun CekiukasApp(
    viewModel: CekiukasViewModel,
    pendingWidgetAction: String? = null,
    onWidgetActionConsumed: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var openExpenseWithoutReceiptSignal by remember { mutableIntStateOf(0) }
    val bottomTabs = remember {
        listOf(
            BottomTab(Routes.HOME, "Namai", Icons.Outlined.Home, Icons.Filled.Home),
            BottomTab(
                Routes.RECEIPTS,
                "Čekiai",
                Icons.AutoMirrored.Outlined.ReceiptLong,
                Icons.AutoMirrored.Filled.ReceiptLong
            ),
            BottomTab(Routes.SHELF, "Kainos", Icons.Outlined.Storefront, Icons.Filled.Storefront),
            BottomTab(Routes.MONEY, "Analizė", Icons.Outlined.PieChart, Icons.Filled.PieChart)
        )
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in topLevelRoutes

    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val statisticsState by viewModel.statisticsState.collectAsStateWithLifecycle()
    val allReceipts by viewModel.allReceipts.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val apiKeysByProvider by viewModel.apiKeysFlow.collectAsStateWithLifecycle()
    val settings by viewModel.settingsFlow.collectAsStateWithLifecycle()
    val safeVaultEntries by viewModel.safeVaultEntries.collectAsStateWithLifecycle()
    val hasActiveApiKey = settings.aiEnabled && !apiKeysByProvider[settings.aiProvider].isNullOrBlank()
    val recurringEntries by viewModel.recurringEntries.collectAsStateWithLifecycle()
    val learnedRules by viewModel.categoryRules.collectAsStateWithLifecycle()
    val categoryTree by viewModel.categoryTree.collectAsStateWithLifecycle()
    val pendingReceipts by viewModel.pendingReceipts.collectAsStateWithLifecycle()
    val shoppingList by viewModel.shoppingList.collectAsStateWithLifecycle()
    val isProcessingQueue by viewModel.isProcessingQueue.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()

    val showBackupReminder = remember(allReceipts.size, settings.lastBackupTimestamp) {
        val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
        allReceipts.size >= 5 && (System.currentTimeMillis() - settings.lastBackupTimestamp) > thirtyDaysMs
    }

    if (!settings.hasCompletedOnboarding && allReceipts.isEmpty()) {
        OnboardingScreen(
            selectedProvider = settings.aiProvider,
            apiKeysByProvider = apiKeysByProvider,
            onSelectProvider = viewModel::setAiProvider,
            onSaveApiKey = viewModel::saveApiKey,
            onFinish = viewModel::completeOnboarding
        )
        return
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun handleReceiptUri(uri: Uri) {
        viewModel.analyzeReceipt(uri) {
            navController.navigate(Routes.REVIEW) {
                launchSingleTop = true
            }
        }
    }

    fun handleReceiptUris(uris: List<Uri>) {
        viewModel.analyzeReceipts(uris) {
            navController.navigate(Routes.REVIEW) {
                launchSingleTop = true
            }
        }
    }

    fun showToast(message: String) {
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    LaunchedEffect(pendingWidgetAction) {
        when (pendingWidgetAction) {
            CekiukasAppWidgetProvider.ACTION_SCAN -> {
                navController.navigate(Routes.SCAN) {
                    launchSingleTop = true
                }
                onWidgetActionConsumed()
            }
            CekiukasAppWidgetProvider.ACTION_EXPENSE_NO_RECEIPT -> {
                navigateTopLevel(Routes.HOME)
                openExpenseWithoutReceiptSignal++
                onWidgetActionConsumed()
            }
        }
    }

    val parallaxTilt = rememberParallaxTiltState()

    CompositionLocalProvider(LocalParallaxTilt provides parallaxTilt) {
        EmeraldAuroraBackground(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.fillMaxSize()
                ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        state = homeState,
                        allReceipts = allReceipts,
                        categoryTree = categoryTree,
                        defaultNoReceiptCategory = settings.lastNoReceiptCategory,
                        defaultNoReceiptSubcategory = settings.lastNoReceiptSubcategory,
                        recurringEntries = recurringEntries,
                        pendingReceipts = pendingReceipts,
                        isProcessingQueue = isProcessingQueue,
                        showBackupReminder = showBackupReminder,
                        onOpenSettings = {
                            navController.navigate(Routes.MORE) {
                                launchSingleTop = true
                            }
                        },
                        onOpenAllReceipts = { navigateTopLevel(Routes.RECEIPTS) },
                        onOpenAnalytics = { navigateTopLevel(Routes.MONEY) },
                        onAskAiAssistant = viewModel::askFinanceAssistant,
                        onProcessPendingQueue = {
                            viewModel.processPendingQueue { msg -> showToast(msg) }
                        },
                        onConfirmRecurringExpenses = { chosen ->
                            viewModel.confirmRecurringExpenses(chosen) { count ->
                                showToast("Įtraukta pastovių išlaidų: $count")
                            }
                        },
                        onPreviousPeriod = viewModel::previousHomePeriod,
                        onNextPeriod = viewModel::nextHomePeriod,
                        onJumpToDate = { picked -> viewModel.jumpToDate(picked, switchOutOfAllRange = false) },
                        onReceiptClick = { id -> navController.navigate(Routes.detail(id)) },
                        onOpenCamera = {
                            navController.navigate(Routes.SCAN) {
                                launchSingleTop = true
                            }
                        },
                        onOpenUtilityBill = {
                            navController.navigate(Routes.UTILITY_BILL) {
                                launchSingleTop = true
                            }
                        },
                        openExpenseWithoutReceiptSignal = openExpenseWithoutReceiptSignal,
                        onAddExpenseWithoutReceipt = { title, amount, category, subcategory, dateIso, attachmentPath ->
                            viewModel.addExpenseWithoutReceipt(
                                title = title,
                                amount = amount,
                                category = category,
                                subcategory = subcategory,
                                dateIso = dateIso,
                                attachmentImagePath = attachmentPath
                            ) {
                                showToast("Išlaida be čekio išsaugota")
                            }
                        },
                        onAddIncome = { title, amount, dateIso ->
                            viewModel.addIncome(title, amount, dateIso) {
                                showToast("Pajamos išsaugotos")
                            }
                        },
                        safeVaultEntries = safeVaultEntries,
                        onLockInSafe = { monthKey, title, amount ->
                            viewModel.lockInSafe(monthKey, title, amount)
                            showToast("Užrakinta seife: ${lt.cekiukas.app.util.Formatters.formatEur(amount)}")
                        },
                        onUnlockFromSafe = { entryId ->
                            viewModel.unlockFromSafe(entryId)
                            showToast("Lėšos atrakintos ir grąžintos į laisvą likutį")
                        }
                    )
                }

                composable(Routes.RECEIPTS) {
                    ReceiptsScreen(
                        state = homeState,
                        allReceipts = allReceipts,
                        onPreviousPeriod = viewModel::previousHomePeriod,
                        onNextPeriod = viewModel::nextHomePeriod,
                        onJumpToDate = { picked -> viewModel.jumpToDate(picked, switchOutOfAllRange = false) },
                        onReceiptClick = { id -> navController.navigate(Routes.detail(id)) },
                        onDeleteReceipt = { id -> viewModel.deleteReceipt(id) },
                        onAddIncome = { title, amount, dateIso ->
                            viewModel.addIncome(title, amount, dateIso) {
                                showToast("Pajamos išsaugotos")
                            }
                        },
                        onDeleteIncome = { incomeId ->
                            viewModel.deleteIncome(incomeId) {
                                showToast("Pajamų įrašas ištrintas")
                            }
                        }
                    )
                }

                composable(Routes.SHELF) {
                    ShelfScreen(
                        receipts = allReceipts,
                        pinnedProducts = settings.pinnedShelfProducts,
                        accumulatedDeposit = settings.accumulatedDeposit,
                        shoppingList = shoppingList,
                        onAddShoppingItem = { name, qty ->
                            viewModel.addShoppingListItem(name, qty)
                            showToast("Pridėta į pirkinių sąrašą: $name")
                        },
                        onToggleShoppingChecked = viewModel::toggleShoppingItemChecked,
                        onDeleteShoppingItem = viewModel::deleteShoppingListItem,
                        onClearCheckedShopping = {
                            viewModel.clearCheckedShoppingItems()
                            showToast("Pažymėtos prekės išvalytos")
                        },
                        onReturnDeposit = { returned ->
                            viewModel.returnDepositAmount(returned)
                            showToast("Grąžinta taros: ${lt.cekiukas.app.util.Formatters.formatEur(returned)}")
                        },
                        onResetDeposit = {
                            viewModel.resetAccumulatedDeposit()
                            showToast("Taros likutis nurašytas (0,00 €)")
                        },
                        onTogglePin = viewModel::togglePinnedShelfProduct,
                        onUpdateItemSpecificName = { itemId, newSpecific ->
                            viewModel.updateItemSpecificName(itemId, newSpecific) {
                                showToast("Priskirta prekei: $newSpecific")
                            }
                        },
                        onUpdateItemsSpecificName = { itemIds, newSpecific ->
                            viewModel.updateItemsSpecificName(itemIds, newSpecific) {
                                showToast("Sujungta į: $newSpecific")
                            }
                        }
                    )
                }

                composable(Routes.MONEY) {
                    MoneyScreen(
                        state = statisticsState,
                        allReceipts = allReceipts,
                        onRangeSelected = viewModel::setStatsRange,
                        onPreviousPeriod = viewModel::previousPeriod,
                        onNextPeriod = viewModel::nextPeriod,
                        onJumpToDate = { picked -> viewModel.jumpToDate(picked, switchOutOfAllRange = true) },
                        onUpsertInflationItem = { id, name, base, curr, qty ->
                            viewModel.upsertInflationItem(id, name, base, curr, qty) {
                                showToast("Infliacijos krepšelis atnaujintas")
                            }
                        },
                        onDeleteInflationItem = { id ->
                            viewModel.deleteInflationItem(id) {
                                showToast("Prekė pašalinta iš krepšelio")
                            }
                        },
                        onSaveExpectedInflation = { pct ->
                            viewModel.saveExpectedInflationPercent(pct) {
                                showToast(
                                    if (pct != null) "Numatoma infliacija išsaugota" else "Numatoma infliacija išvalyta"
                                )
                            }
                        },
                        onReceiptClick = { id -> navController.navigate(Routes.detail(id)) }
                    )
                }

                composable(Routes.MORE) {
                    SettingsScreen(
                        settings = settings,
                        apiKeysByProvider = apiKeysByProvider,
                        recurringEntries = recurringEntries,
                        learnedRules = learnedRules,
                        categoryTree = categoryTree,
                        allReceipts = allReceipts,
                        onShowBasketChange = viewModel::setShowBasketComposition,
                        onIncludeLoyaltyChange = viewModel::setIncludeLoyaltyInSpending,
                        onLanguageChange = { lang ->
                            viewModel.setLanguage(lang)
                            val updatedStrings = lt.cekiukas.app.ui.theme.appStringsFor(lang)
                            showToast("${updatedStrings.languageHeading}: ${updatedStrings.languageLabel(lang)}")
                        },
                        onThemeModeChange = viewModel::setThemeMode,
                        onPeriodStartDayChange = viewModel::setPeriodStartDay,
                        onReserveRecurringChange = viewModel::setReserveRecurringBills,
                        onNotificationsEnabledChange = { enabled ->
                            viewModel.setNotificationsEnabled(enabled)
                            showToast(
                                if (enabled) "Pranešimai (garantijos ir biudžetas) įjungti"
                                else "Pranešimai išjungti"
                            )
                        },
                        onNotifyMonthlyChange = viewModel::setNotifyMonthlyOverview,
                        onNotifyLimitChange = viewModel::setNotifyLimitThreshold,
                        onNotifyWeeklyChange = viewModel::setNotifyWeeklyReminder,
                        onAddRecurring = { title, amount, isIncome, day, cat ->
                            viewModel.addRecurringEntry(title, amount, isIncome, day, cat) {
                                showToast(if (isIncome) "Pasikartojančios pajamos pridėtos" else "Pasikartojantis mokėjimas pridėtas")
                            }
                        },
                        onDeleteRecurring = { id ->
                            viewModel.deleteRecurringEntry(id) {
                                showToast("Įrašas pašalintas")
                            }
                        },
                        onAddCategory = { name, iconKey, colorHex, parentId ->
                            viewModel.addCategory(name, iconKey, colorHex, parentId) {
                                showToast(if (parentId == null) "Kategorija „$name“ sukurta" else "Subkategorija „$name“ pridėta")
                            }
                        },
                        onUpdateCategory = { cat, newName, newIconKey, newColorHex ->
                            viewModel.updateCategory(cat, newName, newIconKey, newColorHex) {
                                showToast("Kategorija atnaujinta")
                            }
                        },
                        onDeleteCategory = { cat ->
                            viewModel.deleteCategory(cat) {
                                showToast("„${cat.name}“ ištrinta")
                            }
                        },
                        onSaveCategoryLimits = { limitsById, limitsByName ->
                            viewModel.saveCategoryLimits(limitsById, limitsByName) {
                                showToast("Mėnesio limitai išsaugoti (${limitsByName.size} kat.)")
                            }
                        },
                        onDeleteCategoryRule = { normalizedName ->
                            viewModel.deleteCategoryRule(normalizedName) {
                                showToast("Kategorijos taisyklė pašalinta")
                            }
                        },
                        onForgetAllRules = {
                            viewModel.clearAllLearnedRules {
                                showToast("Visi kategorijų pataisymai pamiršti")
                            }
                        },
                        onRecategorizeAll = {
                            viewModel.recategorizeAllByDictionary { count ->
                                showToast(
                                    if (count > 0) "Perskirstyta prekių: $count" else "Visos prekės jau atitinka žodyną"
                                )
                            }
                        },
                        onFixUnrecognizedItem = { item, newCat ->
                            viewModel.fixUnrecognizedItem(item.id, item.name, newCat) {
                                showToast("„${item.name}“ → $newCat (įsiminta)")
                            }
                        },
                        backupState = backupState,
                        defaultBackupFileName = viewModel::defaultBackupFileName,
                        defaultCsvFileName = viewModel::defaultCsvFileName,
                        onSaveBackupToUri = { uri -> viewModel.saveBackupToUri(uri, ::showToast) },
                        onShareBackup = { viewModel.shareBackupFile(::showToast) },
                        onSaveCsvToUri = { uri, type -> viewModel.saveCsvToUri(uri, type, ::showToast) },
                        onShareCsv = { type -> viewModel.shareCsvFile(type, ::showToast) },
                        onInspectBackupUri = viewModel::inspectCekiukasBackupUri,
                        onConfirmRestoreBackup = { mode -> viewModel.confirmRestoreBackup(mode, ::showToast) },
                        onInspectExternalImportUri = viewModel::inspectExternalImportUri,
                        onExecuteCsvImport = { mapping -> viewModel.executeCsvImport(mapping, ::showToast) },
                        onExecuteForeignJsonImport = { viewModel.executeForeignJsonImport(::showToast) },
                        onDismissBackupDialogs = viewModel::clearBackupDialogs,
                        onResetFinancialData = { viewModel.resetFinancialData(::showToast) },
                        onSaveOfficialInflation = { parsed ->
                            viewModel.saveOfficialAnnualInflationPercent(parsed) {
                                showToast(
                                    if (parsed != null) {
                                        "Oficiali infliacija išsaugota: ${lt.cekiukas.app.util.Formatters.formatCleanPercentLt(parsed.toDouble())} %"
                                    } else {
                                        "Oficiali infliacija išvalyta"
                                    }
                                )
                            }
                        },
                        onAiEnabledChange = viewModel::setAiEnabled,
                        onAiProviderChange = viewModel::setAiProvider,
                        onSaveApiKey = viewModel::saveApiKey,
                        onClearApiKey = viewModel::clearApiKey,
                        isCheckingUpdate = updateState.isChecking,
                        updateStatusMessage = updateState.statusMessage,
                        onCheckForUpdates = {
                            viewModel.checkForAppUpdate(silent = false) { msg -> showToast(msg) }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SCAN) {
                    ScanScreen(
                        isAnalyzing = scanState.isAnalyzing,
                        hasApiKey = hasActiveApiKey,
                        onImageSelected = ::handleReceiptUri,
                        onImagesSelected = ::handleReceiptUris,
                        onEnqueueForLater = { uri ->
                            viewModel.enqueueReceiptForLater(uri) { msg ->
                                showToast(msg)
                                navController.popBackStack()
                            }
                        },
                        onManualEntry = {
                            viewModel.startManualDraft()
                            navController.navigate(Routes.REVIEW)
                        },
                        onOpenSettings = {
                            navController.popBackStack()
                            navController.navigate(Routes.MORE) {
                                launchSingleTop = true
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.REVIEW) {
                    val activeDraft = draft
                    if (activeDraft != null) {
                        val duplicateCandidate = remember(
                            activeDraft.existingReceiptId,
                            activeDraft.storeName,
                            activeDraft.dateIso,
                            activeDraft.totalAmount,
                            allReceipts
                        ) {
                            viewModel.findDuplicateReceipt(activeDraft)
                        }
                        ReviewReceiptScreen(
                            draft = activeDraft,
                            duplicateCandidate = duplicateCandidate,
                            onStoreNameChange = viewModel::updateDraftStoreName,
                            onDateChange = viewModel::updateDraftDate,
                            onTotalChange = viewModel::updateDraftTotal,
                            onDiscountSavedChange = viewModel::updateDraftDiscountSaved,
                            onLoyaltyUsedChange = viewModel::updateDraftLoyaltyUsed,
                            onLoyaltyEarnedChange = viewModel::updateDraftLoyaltyEarned,
                            onDepositAmountChange = viewModel::updateDraftDepositAmount,
                            onWarrantyChange = viewModel::updateDraftWarranty,
                            onPrimaryCategoryChange = viewModel::updateDraftPrimaryCategory,
                            onRecalculateTotal = viewModel::recalculateDraftTotalFromItems,
                            onUpsertItem = viewModel::upsertDraftItem,
                            onLearnCategoryRule = { itemName, category, subcategory ->
                                viewModel.learnCategoryRule(itemName, category, subcategory) {
                                    showToast("Įsiminta taisyklė: „$itemName“ → $category")
                                }
                            },
                            onDeleteItem = viewModel::removeDraftItem,
                            onSave = {
                                viewModel.saveDraft {
                                    navController.popBackStack(Routes.HOME, inclusive = false)
                                    navigateTopLevel(Routes.HOME)
                                    showToast("Čekis sėkmingai išsaugotas!")
                                }
                            },
                            onCancel = {
                                viewModel.discardDraft()
                                navController.popBackStack()
                            }
                        )
                    }
                }

                composable(Routes.UTILITY_BILL) {
                    UtilityBillScreen(
                        electricityTariffZones = settings.electricityTariffZones,
                        onElectricityTariffZonesChange = viewModel::setElectricityTariffZones,
                        onBack = { navController.popBackStack() },
                        onSave = { providerName, amount, category, subcategory, dateIso, quantity, unit, quantityDisplayOverride, notes, addToRecurring ->
                            viewModel.addUtilityBill(
                                providerName = providerName,
                                amount = amount,
                                category = category,
                                subcategory = subcategory,
                                dateIso = dateIso,
                                quantity = quantity,
                                unit = unit,
                                quantityDisplayOverride = quantityDisplayOverride,
                                notes = notes,
                                addToRecurring = addToRecurring
                            ) { addedRecurring ->
                                navController.popBackStack()
                                showToast(
                                    if (addedRecurring) {
                                        "Sąskaita išsaugota ir pridėta prie nuolatinių išlaidų"
                                    } else {
                                        "Sąskaita išsaugota"
                                    }
                                )
                            }
                        }
                    )
                }

                composable(
                    route = Routes.DETAIL,
                    arguments = listOf(navArgument("receiptId") { type = NavType.LongType })
                ) { entry ->
                    val receiptId = entry.arguments?.getLong("receiptId") ?: return@composable
                    val receiptFlow = remember(receiptId) { viewModel.observeReceipt(receiptId) }
                    val receiptWithItems by receiptFlow.collectAsStateWithLifecycle(initialValue = null)

                    ReceiptDetailScreen(
                        receiptWithItems = receiptWithItems,
                        onBack = { navController.popBackStack() },
                        onEdit = { item ->
                            viewModel.editExistingReceipt(item)
                            navController.navigate(Routes.REVIEW)
                        },
                        onChangeCategory = { id, newCat ->
                            viewModel.changeSavedReceiptCategory(id, newCat) {
                                showToast("Kategorija pakeista į „$newCat“")
                            }
                        },
                        onDelete = { id ->
                            viewModel.deleteReceipt(id) {
                                navController.popBackStack()
                                showToast("Čekis ištrintas")
                            }
                        },
                        onSplitCopied = { msg -> showToast(msg) }
                    )
                }
            }

            if (showBottomBar) {
                EmeraldFloatingBottomBar(
                    tabs = bottomTabs,
                    currentRoute = currentRoute,
                    onTabSelected = ::navigateTopLevel,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = if (showBottomBar) 94.dp else 12.dp)
            )
        }

        if (scanState.isAnalyzing) {
            AnalyzingOverlay(
                stageMessage = scanState.stageMessage,
                elapsedSeconds = scanState.elapsedSeconds,
                previewUri = scanState.previewUri,
                isPdf = scanState.isPdf
            )
        }

        scanState.errorMessage?.let { errorMsg ->
            ScanErrorDialog(
                message = errorMsg,
                isMissingApiKey = scanState.isMissingApiKey,
                isNetworkError = scanState.isNetworkError,
                canRetry = scanState.lastImageUri != null,
                onRetry = {
                    viewModel.retryLastScan {
                        navController.navigate(Routes.REVIEW) {
                            launchSingleTop = true
                        }
                    }
                },
                onSaveToQueue = {
                    viewModel.enqueueLastFailedScan { msg ->
                        showToast(msg)
                        if (currentRoute == Routes.SCAN) {
                            navController.popBackStack()
                        }
                    }
                },
                onDismiss = viewModel::clearScanError,
                onOpenSettings = {
                    viewModel.clearScanError()
                    if (currentRoute == Routes.SCAN) {
                        navController.popBackStack()
                    }
                    navController.navigate(Routes.MORE) {
                        launchSingleTop = true
                    }
                },
                onManualEntry = {
                    viewModel.clearScanError()
                    viewModel.startManualDraft()
                    navController.navigate(Routes.REVIEW)
                }
            )
        }
        if (updateState.showDialog && updateState.availableRelease != null) {
            AppUpdateDialog(
                state = updateState,
                onDismiss = viewModel::dismissUpdateDialog,
                onUpdateClick = viewModel::startAppUpdateDownloadOrInstall
            )
        }
        }
    }
}
