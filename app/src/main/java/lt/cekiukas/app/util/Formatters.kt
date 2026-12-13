package lt.cekiukas.app.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

object Formatters {
    private val ltLocale = Locale.forLanguageTag("lt-LT")

    private val currencyFormat = DecimalFormat("#,##0.00", DecimalFormatSymbols(ltLocale).apply {
        decimalSeparator = ','
        groupingSeparator = ' '
    })

    private val quantityFormat = DecimalFormat("0.###", DecimalFormatSymbols(ltLocale).apply {
        decimalSeparator = ','
    })

    private val lithuanianMonths = listOf(
        "sausis",
        "vasaris",
        "kovas",
        "balandis",
        "gegužė",
        "birželis",
        "liepa",
        "rugpjūtis",
        "rugsėjis",
        "spalis",
        "lapkritis",
        "gruodis"
    )

    private val lithuanianMonthsGenitive = listOf(
        "sausio",
        "vasario",
        "kovo",
        "balandžio",
        "gegužės",
        "birželio",
        "liepos",
        "rugpjūčio",
        "rugsėjo",
        "spalio",
        "lapkričio",
        "gruodžio"
    )

    fun formatEur(amount: Double): String = "${currencyFormat.format(amount)} €"

    private val shortMonths = listOf(
        "saus.", "vas.", "kov.", "bal.", "geg.", "birž.",
        "liep.", "rugp.", "rugs.", "spal.", "lapkr.", "gruod."
    )

    private val weekdays = listOf(
        "pirmadienis", "antradienis", "trečiadienis", "ketvirtadienis",
        "penktadienis", "šeštadienis", "sekmadienis"
    )

    /** pvz., „2026 m. gruodžio 10 – sausio 9“ arba „2026 m. gruodžio 1 – 31“ */
    fun formatPeriodLt(start: LocalDate, end: LocalDate): String {
        val startMonth = lithuanianMonthsGenitive[start.monthValue - 1]
        return if (start.year == end.year && start.monthValue == end.monthValue) {
            "${start.year} m. $startMonth ${start.dayOfMonth} – ${end.dayOfMonth}"
        } else {
            val endMonth = lithuanianMonthsGenitive[end.monthValue - 1]
            "${start.year} m. $startMonth ${start.dayOfMonth} – $endMonth ${end.dayOfMonth}"
        }
    }

    /** pvz., „sausio 9 d.“ */
    fun formatDayMonthLt(date: LocalDate): String =
        "${lithuanianMonthsGenitive[date.monthValue - 1]} ${date.dayOfMonth} d."

    /** pvz., „gruod. 12“ */
    fun formatShortDate(date: LocalDate): String =
        "${shortMonths[date.monthValue - 1]} ${date.dayOfMonth}"

    /** „Šiandien“, „Vakar“ arba „gruodžio 8 d., pirmadienis“ */
    fun formatDayHeader(date: LocalDate, today: LocalDate = LocalDate.now()): String {
        return when (date) {
            today -> "Šiandien"
            today.minusDays(1) -> "Vakar"
            else -> {
                val base = "${formatDayMonthLt(date)}, ${weekdays[date.dayOfWeek.value - 1]}"
                if (date.year != today.year) "${date.year} m. $base" else base
            }
        }
    }

    fun formatQuantity(qty: Double): String = quantityFormat.format(qty)

    fun formatYearMonthLt(yearMonth: YearMonth): String {
        val monthName = lithuanianMonths[yearMonth.monthValue - 1]
        return "${yearMonth.year} m. $monthName"
    }

    fun formatDateLt(isoDate: String): String {
        return try {
            val date = LocalDate.parse(isoDate)
            val monthGen = lithuanianMonthsGenitive[date.monthValue - 1]
            "${date.year} m. $monthGen ${date.dayOfMonth} d."
        } catch (_: Exception) {
            isoDate
        }
    }

    fun formatPriceInput(amount: Double): String {
        return String.format(Locale.US, "%.2f", amount)
    }

    fun parseDecimalInput(input: String): Double? {
        return input.trim().replace(',', '.').toDoubleOrNull()
    }

    /**
     * Tiksliai konvertuoja tekstą („4,8“ arba „4.8“) į suapvalintą BigDecimal (iki 2 skaitmenų po kablelio),
     * kad niekada neatsirastų slankiojo kablelio paklaidų (pvz. 4.800000190734863).
     */
    fun parseCleanPercent(input: String): BigDecimal? {
        val cleaned = input.trim().replace(',', '.').replace("%", "").trim()
        if (cleaned.isEmpty()) return null
        return runCatching {
            BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        }.getOrNull()
    }

    /**
     * Formatavimas lietuvišku kableliu be perteklinių nulių ir be slankiojo kablelio klaidų (pvz. „4,8“).
     */
    fun formatCleanPercentLt(value: Double): String {
        val bd = BigDecimal.valueOf(value)
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        val plain = if (bd.compareTo(BigDecimal.ZERO) == 0) "0" else bd.toPlainString()
        return plain.replace('.', ',')
    }
}
