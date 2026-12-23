package lt.cekiukas.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import lt.cekiukas.app.data.model.CategoryCatalog
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.YearMonth
import java.util.UUID
import kotlin.math.roundToInt

@Serializable
data class SafeVaultEntry(
    val id: String = UUID.randomUUID().toString(),
    val monthKey: String,
    val title: String,
    val amount: Double,
    val createdAt: Long = System.currentTimeMillis()
)

data class GeminiModelOption(
    val id: String,
    val displayName: String,
    val isDynamic: Boolean = false
)

enum class AppThemeMode(val id: String, val label: String) {
    SYSTEM("system", "Sistemos"),
    LIGHT("light", "Šviesi"),
    DARK("dark", "Tamsi");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class AppLanguage(val code: String, val label: String) {
    SYSTEM("system", "Sistemos kalba"),
    LT("lt", "Lietuvių"),
    EN("en", "English"),
    RU("ru", "Русский"),
    PL("pl", "Polski");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class AiProvider(val id: String, val label: String) {
    GEMINI("gemini", "Gemini"),
    CHATGPT("chatgpt", "ChatGPT"),
    CLAUDE("claude", "Claude");

    companion object {
        fun fromId(id: String?): AiProvider =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GEMINI
    }
}

data class AppSettings(
    val showBasketComposition: Boolean = true,
    val includeLoyaltyInSpending: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val periodStartDay: Int = 1,
    val notifyMonthlyOverview: Boolean = true,
    val notifyLimitThreshold: Boolean = true,
    val notifyWeeklyReminder: Boolean = false,
    val categoryLimits: Map<String, Double> = emptyMap(),
    val expectedInflationPercent: Double? = null,
    val officialAnnualInflationPercent: Double? = null,
    val pinnedShelfProducts: Set<String> = emptySet(),
    val aiEnabled: Boolean = true,
    val aiProvider: AiProvider = AiProvider.GEMINI,
    val accumulatedDeposit: Double = 0.0,
    val reserveRecurringBills: Boolean = true,
    val aiMonthlyScanCount: Int = 0,
    val aiAverageScanSeconds: Double = 0.0,
    val hasCompletedOnboarding: Boolean = false,
    val lastBackupTimestamp: Long = 0L,
    val notificationsEnabled: Boolean = false,
    val electricityTariffZones: Int = 1,
    val lastNoReceiptCategory: String? = null,
    val lastNoReceiptSubcategory: String? = null
)

class SecurePreferences(context: Context) {

    private val prefs: SharedPreferences = createEncryptedPrefs(context)
    private val json = Json { ignoreUnknownKeys = true }

    private val _apiKeysFlow = MutableStateFlow(readAllApiKeys())
    val apiKeysFlow: StateFlow<Map<AiProvider, String>> = _apiKeysFlow.asStateFlow()

    private val _apiKeyFlow = MutableStateFlow(getApiKey(AiProvider.GEMINI))
    val apiKeyFlow: StateFlow<String> = _apiKeyFlow.asStateFlow()

    private val _modelFlow = MutableStateFlow(getModel())
    val modelFlow: StateFlow<String> = _modelFlow.asStateFlow()

    private val _periodStartDayFlow = MutableStateFlow(getPeriodStartDay())
    val periodStartDayFlow: StateFlow<Int> = _periodStartDayFlow.asStateFlow()

    private val _settingsFlow = MutableStateFlow(readSettings())
    val settingsFlow: StateFlow<AppSettings> = _settingsFlow.asStateFlow()

    private val _safeVaultEntriesFlow = MutableStateFlow(readSafeVaultEntries())
    val safeVaultEntriesFlow: StateFlow<List<SafeVaultEntry>> = _safeVaultEntriesFlow.asStateFlow()

    private fun readSafeVaultEntries(): List<SafeVaultEntry> {
        val raw = prefs.getString(KEY_SAFE_VAULT_ENTRIES, "[]").orEmpty()
        return runCatching {
            json.decodeFromString<List<SafeVaultEntry>>(raw)
                .filter { it.amount > 0.0 && it.monthKey.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun saveSafeVaultEntries(entries: List<SafeVaultEntry>) {
        val encoded = runCatching { json.encodeToString(entries) }.getOrDefault("[]")
        prefs.edit().putString(KEY_SAFE_VAULT_ENTRIES, encoded).apply()
        _safeVaultEntriesFlow.value = entries
    }

    fun addSafeVaultEntry(monthKey: String, title: String, amount: Double) {
        val cleanAmount = (amount * 100.0).roundToInt() / 100.0
        if (cleanAmount <= 0.0 || monthKey.isBlank()) return
        val cleanTitle = title.trim().ifBlank { "Rezervas" }
        val entry = SafeVaultEntry(
            id = UUID.randomUUID().toString(),
            monthKey = monthKey.trim(),
            title = cleanTitle,
            amount = cleanAmount
        )
        saveSafeVaultEntries(_safeVaultEntriesFlow.value + entry)
    }

    fun removeSafeVaultEntry(entryId: String) {
        val updated = _safeVaultEntriesFlow.value.filterNot { it.id == entryId }
        saveSafeVaultEntries(updated)
    }

    fun replaceSafeVaultEntries(entries: List<SafeVaultEntry>) {
        val cleaned = entries
            .filter { it.amount > 0.0 && it.monthKey.isNotBlank() }
            .map { e ->
                e.copy(
                    id = e.id.ifBlank { UUID.randomUUID().toString() },
                    monthKey = e.monthKey.trim(),
                    title = e.title.trim().ifBlank { "Rezervas" },
                    amount = (e.amount * 100.0).roundToInt() / 100.0
                )
            }
        saveSafeVaultEntries(cleaned)
    }

    fun mergeSafeVaultEntries(entries: List<SafeVaultEntry>) {
        if (entries.isEmpty()) return
        val existing = _safeVaultEntriesFlow.value
        val existingKeys = existing.map {
            "${it.monthKey.trim()}|${it.title.trim().lowercase()}|${(it.amount * 100.0).roundToInt()}"
        }.toMutableSet()
        val toAdd = entries
            .filter { it.amount > 0.0 && it.monthKey.isNotBlank() }
            .mapNotNull { e ->
                val cleanAmt = (e.amount * 100.0).roundToInt() / 100.0
                val cleanTitle = e.title.trim().ifBlank { "Rezervas" }
                val cleanMonth = e.monthKey.trim()
                val key = "$cleanMonth|${cleanTitle.lowercase()}|${(cleanAmt * 100.0).roundToInt()}"
                if (existingKeys.add(key)) {
                    e.copy(
                        id = e.id.ifBlank { UUID.randomUUID().toString() },
                        monthKey = cleanMonth,
                        title = cleanTitle,
                        amount = cleanAmt
                    )
                } else {
                    null
                }
            }
        if (toAdd.isNotEmpty()) {
            saveSafeVaultEntries(existing + toAdd)
        }
    }

    fun clearSafeVaultEntries() {
        saveSafeVaultEntries(emptyList())
    }

    private fun prefKeyFor(provider: AiProvider): String = when (provider) {
        AiProvider.GEMINI -> KEY_GEMINI_API_KEY
        AiProvider.CHATGPT -> KEY_OPENAI_API_KEY
        AiProvider.CLAUDE -> KEY_CLAUDE_API_KEY
    }

    private fun readAllApiKeys(): Map<AiProvider, String> = mapOf(
        AiProvider.GEMINI to prefs.getString(KEY_GEMINI_API_KEY, "")?.replace("\\s+".toRegex(), "").orEmpty(),
        AiProvider.CHATGPT to prefs.getString(KEY_OPENAI_API_KEY, "")?.replace("\\s+".toRegex(), "").orEmpty(),
        AiProvider.CLAUDE to prefs.getString(KEY_CLAUDE_API_KEY, "")?.replace("\\s+".toRegex(), "").orEmpty()
    )

    fun getApiKey(provider: AiProvider = getAiProvider()): String =
        prefs.getString(prefKeyFor(provider), "")?.replace("\\s+".toRegex(), "").orEmpty()

    fun saveApiKey(provider: AiProvider, apiKey: String) {
        val cleaned = apiKey.replace("\\s+".toRegex(), "")
        prefs.edit().putString(prefKeyFor(provider), cleaned).commit()
        _apiKeysFlow.value = readAllApiKeys()
        if (provider == AiProvider.GEMINI) {
            _apiKeyFlow.value = cleaned
        }
    }

    fun clearApiKey(provider: AiProvider) {
        prefs.edit().remove(prefKeyFor(provider)).commit()
        _apiKeysFlow.value = readAllApiKeys()
        if (provider == AiProvider.GEMINI) {
            _apiKeyFlow.value = ""
        }
    }

    fun saveApiKey(apiKey: String) = saveApiKey(getAiProvider(), apiKey)

    fun clearApiKey() = clearApiKey(getAiProvider())

    fun isAiEnabled(): Boolean = prefs.getBoolean(KEY_AI_ENABLED, true)

    fun setAiEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AI_ENABLED, enabled).commit()
        _settingsFlow.value = _settingsFlow.value.copy(aiEnabled = enabled)
    }

    fun getAiProvider(): AiProvider = AiProvider.fromId(prefs.getString(KEY_AI_PROVIDER, AiProvider.GEMINI.id))

    fun setAiProvider(provider: AiProvider) {
        prefs.edit().putString(KEY_AI_PROVIDER, provider.id).commit()
        _settingsFlow.value = _settingsFlow.value.copy(aiProvider = provider)
    }

    fun getModel(): String {
        val stored = prefs.getString(KEY_GEMINI_MODEL, DEFAULT_MODEL).orEmpty()
        return normalizeModelId(stored).ifBlank { DEFAULT_MODEL }
    }

    fun saveModel(model: String) {
        val cleaned = normalizeModelId(model).ifBlank { DEFAULT_MODEL }
        prefs.edit().putString(KEY_GEMINI_MODEL, cleaned).apply()
        _modelFlow.value = cleaned
    }

    fun getPeriodStartDay(): Int = prefs.getInt(KEY_PERIOD_START_DAY, 1).coerceIn(1, 31)

    fun savePeriodStartDay(day: Int) {
        val cleaned = day.coerceIn(1, 31)
        prefs.edit().putInt(KEY_PERIOD_START_DAY, cleaned).apply()
        _periodStartDayFlow.value = cleaned
        _settingsFlow.value = _settingsFlow.value.copy(periodStartDay = cleaned)
    }

    fun setShowBasketComposition(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_BASKET, show).apply()
        _settingsFlow.value = _settingsFlow.value.copy(showBasketComposition = show)
    }

    fun setIncludeLoyaltyInSpending(include: Boolean) {
        prefs.edit().putBoolean(KEY_INCLUDE_LOYALTY, include).apply()
        _settingsFlow.value = _settingsFlow.value.copy(includeLoyaltyInSpending = include)
    }

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
        _settingsFlow.value = _settingsFlow.value.copy(language = language)
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.id).apply()
        _settingsFlow.value = _settingsFlow.value.copy(themeMode = mode)
    }

    fun setNotifyMonthlyOverview(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFY_MONTHLY, enabled).apply()
        _settingsFlow.value = _settingsFlow.value.copy(notifyMonthlyOverview = enabled)
    }

    fun setNotifyLimitThreshold(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFY_LIMIT, enabled).apply()
        _settingsFlow.value = _settingsFlow.value.copy(notifyLimitThreshold = enabled)
    }

    fun setNotifyWeeklyReminder(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFY_WEEKLY, enabled).apply()
        _settingsFlow.value = _settingsFlow.value.copy(notifyWeeklyReminder = enabled)
    }

    fun saveExpectedInflationPercent(percent: Double?) {
        if (percent == null) {
            prefs.edit().remove(KEY_EXPECTED_INFLATION).apply()
            _settingsFlow.value = _settingsFlow.value.copy(expectedInflationPercent = null)
        } else {
            val exact = BigDecimal.valueOf(percent).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
            prefs.edit().putString(KEY_EXPECTED_INFLATION, exact.toPlainString()).apply()
            _settingsFlow.value = _settingsFlow.value.copy(expectedInflationPercent = exact.toDouble())
        }
    }

    fun saveOfficialAnnualInflationPercent(percent: BigDecimal?) {
        if (percent == null) {
            prefs.edit().remove(KEY_OFFICIAL_INFLATION).apply()
            _settingsFlow.value = _settingsFlow.value.copy(officialAnnualInflationPercent = null)
        } else {
            val exact = percent.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
            prefs.edit().putString(KEY_OFFICIAL_INFLATION, exact.toPlainString()).apply()
            _settingsFlow.value = _settingsFlow.value.copy(officialAnnualInflationPercent = exact.toDouble())
        }
    }

    fun saveCategoryLimits(limits: Map<String, Double>) {
        val cleaned = limits
            .mapKeys { CategoryCatalog.normalizeCategory(it.key) }
            .filterValues { it > 0.0 }
        val encoded = runCatching { json.encodeToString(cleaned) }.getOrDefault("{}")
        prefs.edit().putString(KEY_CATEGORY_LIMITS, encoded).apply()
        _settingsFlow.value = _settingsFlow.value.copy(categoryLimits = cleaned)
    }

    fun togglePinnedShelfProduct(genericName: String) {
        val cleaned = genericName.trim()
        if (cleaned.isBlank()) return
        val current = _settingsFlow.value.pinnedShelfProducts
        val updated = if (cleaned in current) current - cleaned else current + cleaned
        setPinnedShelfProducts(updated)
    }

    fun setPinnedShelfProducts(products: Set<String>) {
        val cleaned = products.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        val encoded = runCatching { json.encodeToString(cleaned.toList()) }.getOrDefault("[]")
        prefs.edit().putString(KEY_PINNED_SHELF, encoded).apply()
        _settingsFlow.value = _settingsFlow.value.copy(pinnedShelfProducts = cleaned)
    }

    fun setAccumulatedDeposit(amount: Double) {
        val next = (amount.coerceAtLeast(0.0) * 100.0).roundToInt() / 100.0
        prefs.edit().putString(
            KEY_ACCUMULATED_DEPOSIT,
            BigDecimal.valueOf(next).setScale(2, RoundingMode.HALF_UP).toPlainString()
        ).apply()
        _settingsFlow.value = _settingsFlow.value.copy(accumulatedDeposit = next)
    }

    fun addAccumulatedDeposit(delta: Double) {
        if (delta <= 0.0) return
        val next = ((_settingsFlow.value.accumulatedDeposit + delta) * 100.0).roundToInt() / 100.0
        prefs.edit().putString(KEY_ACCUMULATED_DEPOSIT, BigDecimal.valueOf(next).setScale(2, RoundingMode.HALF_UP).toPlainString()).apply()
        _settingsFlow.value = _settingsFlow.value.copy(accumulatedDeposit = next)
    }

    fun subtractAccumulatedDeposit(returnedAmount: Double) {
        if (returnedAmount <= 0.0) return
        val raw = (_settingsFlow.value.accumulatedDeposit - returnedAmount).coerceAtLeast(0.0)
        val next = (raw * 100.0).roundToInt() / 100.0
        prefs.edit().putString(KEY_ACCUMULATED_DEPOSIT, BigDecimal.valueOf(next).setScale(2, RoundingMode.HALF_UP).toPlainString()).apply()
        _settingsFlow.value = _settingsFlow.value.copy(accumulatedDeposit = next)
    }

    fun resetAccumulatedDeposit() {
        prefs.edit().putString(KEY_ACCUMULATED_DEPOSIT, "0.00").apply()
        _settingsFlow.value = _settingsFlow.value.copy(accumulatedDeposit = 0.0)
    }

    fun setReserveRecurringBills(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_RESERVE_RECURRING, enabled).apply()
        _settingsFlow.value = _settingsFlow.value.copy(reserveRecurringBills = enabled)
    }

    fun recordAiScanDuration(durationMs: Long) {
        val currentYm = YearMonth.now().toString()
        val storedYm = prefs.getString(KEY_AI_STATS_MONTH, "").orEmpty()
        val prevCount = if (storedYm == currentYm) prefs.getInt(KEY_AI_STATS_COUNT, 0) else 0
        val prevTotalMs = if (storedYm == currentYm) prefs.getLong(KEY_AI_STATS_TOTAL_MS, 0L) else 0L
        val nextCount = prevCount + 1
        val nextTotalMs = prevTotalMs + durationMs.coerceAtLeast(100L)
        prefs.edit()
            .putString(KEY_AI_STATS_MONTH, currentYm)
            .putInt(KEY_AI_STATS_COUNT, nextCount)
            .putLong(KEY_AI_STATS_TOTAL_MS, nextTotalMs)
            .apply()
        val avgSec = ((nextTotalMs.toDouble() / nextCount / 1000.0) * 10.0).roundToInt() / 10.0
        _settingsFlow.value = _settingsFlow.value.copy(
            aiMonthlyScanCount = nextCount,
            aiAverageScanSeconds = avgSec
        )
    }

    fun setHasCompletedOnboarding(completed: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, completed).apply()
        _settingsFlow.value = _settingsFlow.value.copy(hasCompletedOnboarding = completed)
    }

    fun recordBackupCompleted(timestampMs: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_BACKUP_TS, timestampMs).apply()
        _settingsFlow.value = _settingsFlow.value.copy(lastBackupTimestamp = timestampMs)
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCAL_NOTIFICATIONS_ENABLED, enabled).apply()
        _settingsFlow.value = _settingsFlow.value.copy(notificationsEnabled = enabled)
    }

    fun setElectricityTariffZones(zones: Int) {
        val cleaned = if (zones == 2) 2 else 1
        prefs.edit().putInt(KEY_ELECTRICITY_TARIFF_ZONES, cleaned).apply()
        _settingsFlow.value = _settingsFlow.value.copy(electricityTariffZones = cleaned)
    }

    fun saveLastNoReceiptCategory(category: String, subcategory: String) {
        val cleanedCat = category.trim()
        val cleanedSub = subcategory.trim()
        if (cleanedCat.isBlank()) return
        // Neišsaugome komunalinių / kuro kaip numatytosios „Išlaida be čekio“ kategorijos
        if (cleanedCat.equals(CategoryCatalog.BUSTAS_IR_KOMUNALINES, ignoreCase = true) ||
            cleanedCat.equals(CategoryCatalog.KURAS_IR_SILDYMAS, ignoreCase = true)
        ) {
            return
        }
        prefs.edit()
            .putString(KEY_LAST_NO_RECEIPT_CATEGORY, cleanedCat)
            .putString(KEY_LAST_NO_RECEIPT_SUBCATEGORY, cleanedSub)
            .apply()
        _settingsFlow.value = _settingsFlow.value.copy(
            lastNoReceiptCategory = cleanedCat,
            lastNoReceiptSubcategory = cleanedSub.ifBlank { null }
        )
    }

    fun getLastBudget85NotifiedPeriod(): String =
        prefs.getString(KEY_LAST_BUDGET_85_NOTIFIED_PERIOD, "").orEmpty()

    fun setLastBudget85NotifiedPeriod(periodKey: String) {
        prefs.edit().putString(KEY_LAST_BUDGET_85_NOTIFIED_PERIOD, periodKey).apply()
    }

    private fun readSettings(): AppSettings {
        val limitsJson = prefs.getString(KEY_CATEGORY_LIMITS, "{}").orEmpty()
        val parsedLimits = runCatching {
            json.decodeFromString<Map<String, Double>>(limitsJson)
        }.getOrDefault(emptyMap())
        val pinnedJson = prefs.getString(KEY_PINNED_SHELF, "[]").orEmpty()
        val parsedPinned = runCatching {
            json.decodeFromString<List<String>>(pinnedJson).toSet()
        }.getOrDefault(emptySet())
        val currentYm = YearMonth.now().toString()
        val storedYm = prefs.getString(KEY_AI_STATS_MONTH, "").orEmpty()
        val scanCount = if (storedYm == currentYm) prefs.getInt(KEY_AI_STATS_COUNT, 0) else 0
        val scanTotalMs = if (storedYm == currentYm) prefs.getLong(KEY_AI_STATS_TOTAL_MS, 0L) else 0L
        val avgSec = if (scanCount > 0) ((scanTotalMs.toDouble() / scanCount / 1000.0) * 10.0).roundToInt() / 10.0 else 0.0
        val depositVal = prefs.getString(KEY_ACCUMULATED_DEPOSIT, "0.00")
            ?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val hasAnyApiKey = readAllApiKeys().values.any { it.isNotBlank() }
        val onboardingDone = prefs.getBoolean(KEY_ONBOARDING_DONE, false) || hasAnyApiKey
        val lastBackupTs = prefs.getLong(KEY_LAST_BACKUP_TS, 0L)

        return AppSettings(
            showBasketComposition = prefs.getBoolean(KEY_SHOW_BASKET, true),
            includeLoyaltyInSpending = prefs.getBoolean(KEY_INCLUDE_LOYALTY, false),
            language = AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.SYSTEM.code)),
            themeMode = AppThemeMode.fromId(prefs.getString(KEY_THEME_MODE, AppThemeMode.DARK.id)),
            periodStartDay = getPeriodStartDay(),
            notifyMonthlyOverview = prefs.getBoolean(KEY_NOTIFY_MONTHLY, true),
            notifyLimitThreshold = prefs.getBoolean(KEY_NOTIFY_LIMIT, true),
            notifyWeeklyReminder = prefs.getBoolean(KEY_NOTIFY_WEEKLY, false),
            categoryLimits = parsedLimits,
            expectedInflationPercent = prefs.getString(KEY_EXPECTED_INFLATION, null)?.let {
                runCatching { BigDecimal(it).setScale(2, RoundingMode.HALF_UP).toDouble() }.getOrNull()
            },
            officialAnnualInflationPercent = prefs.getString(KEY_OFFICIAL_INFLATION, null)?.let {
                runCatching { BigDecimal(it).setScale(2, RoundingMode.HALF_UP).toDouble() }.getOrNull()
            },
            pinnedShelfProducts = parsedPinned,
            aiEnabled = isAiEnabled(),
            aiProvider = getAiProvider(),
            accumulatedDeposit = depositVal,
            reserveRecurringBills = prefs.getBoolean(KEY_RESERVE_RECURRING, true),
            aiMonthlyScanCount = scanCount,
            aiAverageScanSeconds = avgSec,
            hasCompletedOnboarding = onboardingDone,
            lastBackupTimestamp = lastBackupTs,
            notificationsEnabled = prefs.getBoolean(KEY_LOCAL_NOTIFICATIONS_ENABLED, false),
            electricityTariffZones = if (prefs.getInt(KEY_ELECTRICITY_TARIFF_ZONES, 1) == 2) 2 else 1,
            lastNoReceiptCategory = prefs.getString(KEY_LAST_NO_RECEIPT_CATEGORY, null)?.takeIf { it.isNotBlank() },
            lastNoReceiptSubcategory = prefs.getString(KEY_LAST_NO_RECEIPT_SUBCATEGORY, null)?.takeIf { it.isNotBlank() }
        )
    }

    companion object {
        private const val PREFS_FILE_NAME = "cekiukas_secure_prefs"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_OPENAI_API_KEY = "openai_api_key"
        private const val KEY_CLAUDE_API_KEY = "claude_api_key"
        private const val KEY_AI_ENABLED = "ai_enabled"
        private const val KEY_AI_PROVIDER = "ai_provider"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_ACCUMULATED_DEPOSIT = "accumulated_deposit_eur"
        private const val KEY_RESERVE_RECURRING = "reserve_recurring_bills"
        private const val KEY_AI_STATS_MONTH = "ai_stats_month"
        private const val KEY_AI_STATS_COUNT = "ai_stats_count"
        private const val KEY_AI_STATS_TOTAL_MS = "ai_stats_total_ms"
        private const val KEY_ONBOARDING_DONE = "has_completed_onboarding"
        private const val KEY_LAST_BACKUP_TS = "last_backup_timestamp"
        private const val KEY_LOCAL_NOTIFICATIONS_ENABLED = "local_notifications_enabled"
        private const val KEY_ELECTRICITY_TARIFF_ZONES = "electricity_tariff_zones"
        private const val KEY_LAST_NO_RECEIPT_CATEGORY = "last_no_receipt_category"
        private const val KEY_LAST_NO_RECEIPT_SUBCATEGORY = "last_no_receipt_subcategory"
        private const val KEY_LAST_BUDGET_85_NOTIFIED_PERIOD = "last_budget_85_notified_period"
        private const val KEY_PERIOD_START_DAY = "budget_period_start_day"
        private const val KEY_SHOW_BASKET = "show_basket_composition"
        private const val KEY_INCLUDE_LOYALTY = "include_loyalty_in_spending"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_NOTIFY_MONTHLY = "notify_monthly_overview"
        private const val KEY_NOTIFY_LIMIT = "notify_limit_threshold"
        private const val KEY_NOTIFY_WEEKLY = "notify_weekly_reminder"
        private const val KEY_CATEGORY_LIMITS = "category_limits_json"
        private const val KEY_EXPECTED_INFLATION = "expected_inflation_percent"
        private const val KEY_OFFICIAL_INFLATION = "official_annual_inflation_percent"
        private const val KEY_PINNED_SHELF = "pinned_shelf_products_json"
        private const val KEY_SAFE_VAULT_ENTRIES = "protected_safe_vault_entries_json"
        const val DEFAULT_MODEL = "gemini-3.5-flash-lite"

        val FALLBACK_MODELS = listOf(
            GeminiModelOption("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite (Numatytasis)"),
            GeminiModelOption("gemini-2.0-flash", "Gemini 2.0 Flash")
        )

        fun normalizeModelId(raw: String): String {
            var cleaned = raw.trim().replace("\\s+".toRegex(), "")
            while (cleaned.startsWith("models/", ignoreCase = true)) {
                cleaned = cleaned.substring("models/".length)
            }
            val colonIdx = cleaned.indexOf(':')
            if (colonIdx > 0) {
                cleaned = cleaned.substring(0, colonIdx)
            }
            return cleaned
        }

        private fun createEncryptedPrefs(context: Context): SharedPreferences {
            return try {
                val masterKey = MasterKey.Builder(context.applicationContext)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    context.applicationContext,
                    PREFS_FILE_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            } catch (_: Exception) {
                context.applicationContext.getSharedPreferences(PREFS_FILE_NAME, Context.MODE_PRIVATE)
            }
        }
    }
}
