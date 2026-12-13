package lt.cekiukas.app.data.model

import java.util.Locale
import kotlin.math.roundToInt

data class NormalizedProductInfo(
    val genericName: String,
    val specificName: String,
    val packageSize: Double?,
    val baseUnit: String?,
    val normalizedPrice: Double,
    val displayUnitLabel: String
)

/**
 * Automatinis bendrinio prekės pavadinimo (be gamintojo), pakuotės dydžio ir
 * vieneto kainos (€/l, €/kg, €/10 vnt., €/vnt.) suvienodinimas „Lentyna“ kainų kreivėms.
 */
object ProductPriceNormalizer {

    private val keywordRules: List<Pair<List<String>, String>> = listOf(
        listOf("vištienos filė", "vistienos file", "višt. fil", "vist. fil") to "Vištienos filė",
        listOf("vištien", "vistien", "broiler") to "Vištiena",
        listOf("kiaulien", "sprandin", "nugarin", "šonin", "sonin") to "Kiauliena",
        listOf("jautien") to "Jautiena",
        listOf("farš", "fars", "smulkint") to "Faršas",
        listOf("lašiš", "lasis") to "Lašiša",
        listOf("silk") to "Silkė",
        listOf("dešrel", "desrel") to "Dešrelės",
        listOf("dešr", "desr") to "Dešra",
        listOf("kump") to "Kumpis",
        listOf("kiaušin", "kiausin") to "Kiaušiniai",
        listOf("sviest") to "Sviestas",
        listOf("kefyr") to "Kefyras",
        listOf("jogurt") to "Jogurtas",
        listOf("varšk", "varsk") to "Varškė",
        listOf("grietinėl", "grietinėlė", "grietinel") to "Grietinėlė",
        listOf("grietin") to "Grietinė",
        listOf("sūrel", "surel") to "Sūrelis",
        listOf("sūr", "suris", "sūrio", "mozzarella", "mocarel", "ferment") to "Sūris",
        listOf("pienas", "pieno", "pien.") to "Pienas",
        listOf("baton") to "Batonas",
        listOf("duon") to "Duona",
        listOf("bandel") to "Bandelės",
        listOf("banan") to "Bananai",
        listOf("obuol") to "Obuoliai",
        listOf("kriauš", "kriaus") to "Kriaušės",
        listOf("apelsin") to "Apelsinai",
        listOf("mandarin") to "Mandarinai",
        listOf("citrin") to "Citrinos",
        listOf("vynuog") to "Vynuogės",
        listOf("brašk", "brask") to "Braškės",
        listOf("bulv") to "Bulvės",
        listOf("pomidor") to "Pomidorai",
        listOf("agurk") to "Agurkai",
        listOf("mork") to "Morkos",
        listOf("svogūn", "svogun") to "Svogūnai",
        listOf("paprik") to "Paprikos",
        listOf("kopūst", "kopust") to "Kopūstai",
        listOf("pievagryb") to "Pievagrybiai",
        listOf("salot") to "Salotos",
        listOf("avokad") to "Avokadai",
        listOf("kav") to "Kava",
        listOf("arbat") to "Arbata",
        listOf("sultys", "sulč", "sulc", "nektar") to "Sultys",
        listOf("vanduo", "vanden", "mineralin") to "Vanduo",
        listOf("aliej") to "Aliejus",
        listOf("cukr") to "Cukrus",
        listOf("milt") to "Miltai",
        listOf("makaron", "spaget") to "Makaronai",
        listOf("ryž", "ryz") to "Ryžiai",
        listOf("grik") to "Grikiai",
        listOf("aviž", "aviz") to "Avižos",
        listOf("šokolad", "sokolad") to "Šokoladas",
        listOf("sausain") to "Sausainiai",
        listOf("ledai", "ledų", "ledu") to "Ledai",
        listOf("tualet") to "Tualetinis popierius",
        listOf("popierin", "rankšluos") to "Popieriniai rankšluosčiai",
        listOf("skalb") to "Skalbimo priemonė",
        listOf("indų", "indu plov") to "Indų ploviklis",
        listOf("šampūn", "sampun") to "Šampūnas",
        listOf("dantų", "dantu past") to "Dantų pasta",
        listOf("dyzel") to "Dyzelinas",
        listOf("benzin") to "Benzinas"
    )

    private val volumeMlRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(ml)\b""", RegexOption.IGNORE_CASE)
    private val volumeLRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(l|ltr)\b""", RegexOption.IGNORE_CASE)
    private val weightGRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(g|gr)\b""", RegexOption.IGNORE_CASE)
    private val weightKgRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(kg)\b""", RegexOption.IGNORE_CASE)
    private val countVntRegex = Regex("""(\d+)\s*(vnt\.?|pcs|pak\.?)\b""", RegexOption.IGNORE_CASE)
    private val quantityStripRegex = Regex(
        """\b\d+(?:[.,]\d+)?\s*(ml|l|ltr|kg|g|gr|vnt\.?|pcs|pak\.?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val packCodeStripRegex = Regex(
        """\b(sk\.?|skard\.?|pet|stikl\.?|but\.?|pak\.?|dėž\.?|dez\.?)\b""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Išvalo seną čekio prekės pavadinimą į tvarkingą konkretų pavadinimą (gamintojas + rūšis),
     * pašalindamas svorį/tūrį/pakuotės trumpinius ir perteklinį didžiųjų raidžių rašymą.
     */
    fun inferSpecificName(rawName: String): String {
        val trimmed = rawName.trim()
        if (trimmed.isBlank()) return "Prekė"

        var s = trimmed
            .replace(quantityStripRegex, " ")
            .replace(packCodeStripRegex, " ")
            .replace(Regex("""(\d+)\.(\d+)\s*%"""), "$1,$2%")
            .replace(Regex("""[,;:/]+$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (s.length < 2) s = trimmed

        // Jei pavadinimas užrašytas DIDŽIOSIOMIS RAIDĖMIS, paverčiame tvarkingu stiliumi
        val letters = s.filter { it.isLetter() }
        val mostlyUpper = letters.length >= 3 && letters.count { it.isUpperCase() } >= (letters.length * 0.75)
        if (mostlyUpper) {
            val ltLocale = Locale.forLanguageTag("lt-LT")
            s = s.lowercase(ltLocale)
                .replaceFirstChar { it.titlecase(ltLocale) }
        } else {
            val ltLocale = Locale.forLanguageTag("lt-LT")
            s = s.replaceFirstChar { if (it.isLowerCase()) it.titlecase(ltLocale) else it.toString() }
        }

        // Suvienodiname dažniausius sutrumpinimus pradžioje
        s = s.replace(Regex("""^Pien\.\s+""", RegexOption.IGNORE_CASE), "Pienas ")
            .replace(Regex("""^Sviest\.\s+""", RegexOption.IGNORE_CASE), "Sviestas ")
            .replace(Regex("""^Kiauš\.\s+""", RegexOption.IGNORE_CASE), "Kiaušiniai ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        return s.ifBlank { trimmed }
    }

    fun inferGenericName(rawName: String): String {
        val cleaned = rawName.trim()
        if (cleaned.isBlank()) return "Prekė"
        val lower = cleaned.lowercase(Locale.getDefault())
        for ((keywords, generic) in keywordRules) {
            if (keywords.any { lower.contains(it) }) {
                return generic
            }
        }
        // Atsarginis variantas: nuimame svorio/tūrio/procentų žymes ir paliekame pirmus 2 žodžius
        val stripped = cleaned
            .replace(Regex("""\d+(?:[.,]\d+)?\s*(%|kg|g|gr|l|ltr|ml|vnt\.?)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val words = stripped.split(" ").filter { it.length > 1 }
        val candidate = words.take(2).joinToString(" ").trim()
        return candidate.ifBlank { cleaned }
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }

    fun parsePackageFromName(rawName: String): Pair<Double, String>? {
        val text = rawName.trim()
        if (text.isBlank()) return null

        volumeMlRegex.find(text)?.let { m ->
            val v = m.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && v > 0.0) return round4(v / 1000.0) to "l"
        }
        volumeLRegex.find(text)?.let { m ->
            val v = m.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && v > 0.0 && v <= 50.0) return round4(v) to "l"
        }
        weightGRegex.find(text)?.let { m ->
            val v = m.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && v > 0.0) return round4(v / 1000.0) to "kg"
        }
        weightKgRegex.find(text)?.let { m ->
            val v = m.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && v > 0.0 && v <= 100.0) return round4(v) to "kg"
        }
        countVntRegex.find(text)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull()
            if (v != null && v > 0.0 && v <= 500.0) return v to "vnt"
        }
        return null
    }

    fun normalizeUnitCode(raw: String?): String? {
        val cleaned = raw?.trim()?.lowercase()?.removeSuffix(".") ?: return null
        return when (cleaned) {
            "l", "ltr", "litras", "litrai" -> "l"
            "ml" -> "ml"
            "kg", "kilogramas" -> "kg"
            "g", "gr", "gramas" -> "g"
            "vnt", "pcs", "pak" -> "vnt"
            else -> null
        }
    }

    fun resolve(
        rawName: String,
        linePrice: Double,
        quantity: Double,
        storedGenericName: String? = null,
        storedSpecificName: String? = null,
        storedPackageSize: Double? = null,
        storedBaseUnit: String? = null,
        storedNormalizedPrice: Double? = null
    ): NormalizedProductInfo {
        val generic = storedGenericName?.trim()?.takeIf { it.isNotBlank() } ?: inferGenericName(rawName)
        val specific = storedSpecificName?.trim()?.takeIf { it.isNotBlank() } ?: inferSpecificName(rawName)
        val safeQty = if (quantity > 0.0) quantity else 1.0
        val packPrice = round2((linePrice / safeQty).coerceAtLeast(0.0))

        var pkgSize = storedPackageSize?.takeIf { it > 0.0 }
        var unit = normalizeUnitCode(storedBaseUnit)

        // Konvertuojame ml -> l ir g -> kg, jei modelis grąžino smulkesnius vienetus
        if (unit == "ml" && pkgSize != null) {
            pkgSize = round4(pkgSize / 1000.0)
            unit = "l"
        } else if (unit == "g" && pkgSize != null) {
            pkgSize = round4(pkgSize / 1000.0)
            unit = "kg"
        }

        if (pkgSize == null || unit == null) {
            val parsed = parsePackageFromName(rawName)
            if (parsed != null) {
                pkgSize = parsed.first
                unit = parsed.second
            }
        }

        val isEggs = generic.equals("Kiaušiniai", ignoreCase = true)
        val (computedNorm, unitLabel) = when {
            unit == "l" && pkgSize != null && pkgSize > 0.0 -> {
                round2(packPrice / pkgSize) to "€/l"
            }
            unit == "kg" && pkgSize != null && pkgSize > 0.0 -> {
                round2(packPrice / pkgSize) to "€/kg"
            }
            unit == "vnt" && pkgSize != null && pkgSize > 0.0 -> {
                if (isEggs || pkgSize >= 6.0) {
                    round2((packPrice / pkgSize) * 10.0) to "€/10 vnt."
                } else {
                    round2(packPrice / pkgSize) to "€/vnt."
                }
            }
            else -> {
                packPrice to "€/vnt."
            }
        }

        val finalNorm = storedNormalizedPrice?.takeIf { it > 0.0 } ?: computedNorm
        return NormalizedProductInfo(
            genericName = generic,
            specificName = specific,
            packageSize = pkgSize,
            baseUnit = unit,
            normalizedPrice = finalNorm,
            displayUnitLabel = unitLabel
        )
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
    private fun round4(value: Double): Double = (value * 10000.0).roundToInt() / 10000.0
}
