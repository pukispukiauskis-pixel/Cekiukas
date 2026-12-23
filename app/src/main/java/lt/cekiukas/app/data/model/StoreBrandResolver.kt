package lt.cekiukas.app.data.model

import java.util.Locale

data class StoreBrand(
    val canonicalName: String,
    val domain: String,
    val monogram: String,
    val brandColorHex: Long,
    val onBrandColorHex: Long = 0xFFFFFFFF,
    val aliases: List<String>
)

/**
 * Išmanus 70+ Lietuvos parduotuvių, degalinių, vaistinių, kavinių, el. parduotuvių ir paslaugų
 * tinklų atpažinimo žodynas (įskaitant juridinius pavadinimus čekiuose ir OCR variantus be diakritikų).
 */
object StoreBrandResolver {

    val brands: List<StoreBrand> = listOf(
        // ---------- Maisto parduotuvės ----------
        StoreBrand("Maxima", "maxima.lt", "M", 0xFFE30613, aliases = listOf("maxima lt", "maxima xxx", "maxima xx", "maxima x", "maxima", "barbora")),
        StoreBrand("Lidl", "lidl.lt", "L", 0xFF0050AA, aliases = listOf("lidl lietuva", "lidl")),
        StoreBrand("IKI", "iki.lt", "IKI", 0xFF009A44, aliases = listOf("iki express", "iki centukas", "palink")),
        StoreBrand("Rimi", "rimi.lt", "R", 0xFFE11B22, aliases = listOf("rimi lietuva", "rimi express", "rimi hyper", "rimi super", "rimi mini", "rimi")),
        StoreBrand("Norfa", "norfa.lt", "N", 0xFF008C45, aliases = listOf("norfos mazmena", "norfa xxl", "norfa xl", "rivona", "norfa")),
        StoreBrand("Aibė", "aibe.lt", "A", 0xFFE6332A, aliases = listOf("aibes aljansas", "aibe")),
        StoreBrand("Šilas", "silas.lt", "Š", 0xFF1E7E34, aliases = listOf("eiguliu silas", "silas")),
        StoreBrand("Express Market", "expressmarket.lt", "EM", 0xFFD32F2F, aliases = listOf("express market", "expressmarket")),
        StoreBrand("Čia Market", "ciamarket.lt", "ČM", 0xFFF57C00, aliases = listOf("cia market", "ciamarket")),
        StoreBrand("Grūstė", "gruste.lt", "G", 0xFF2E7D32, aliases = listOf("gruste")),
        StoreBrand("Kubas", "kubas.lt", "K", 0xFF1565C0, aliases = listOf("kubas", "lupra")),
        StoreBrand("Koops", "koops.lt", "KP", 0xFF388E3C, aliases = listOf("lietuvos kooperatyvu", "koops")),
        StoreBrand("Gulbelė", "gulbele.lt", "GL", 0xFF0277BD, aliases = listOf("gulbele")),
        StoreBrand("Promo Cash&Carry", "promocashcarry.lt", "PR", 0xFFB71C1C, aliases = listOf("cash and carry", "cash&carry", "sanitex", "promo")),
        StoreBrand("Vynoteka", "vynoteka.lt", "V", 0xFF6A1B2A, aliases = listOf("vynoteka", "gelsva")),
        StoreBrand("Bottlery", "bottlery.lt", "B", 0xFF263238, aliases = listOf("bottlery", "mv group")),
        StoreBrand("Assorti", "assorti.lt", "AS", 0xFF4E342E, aliases = listOf("assorti")),
        StoreBrand("Biržų duona", "birzuduona.lt", "BD", 0xFF8D6E63, aliases = listOf("birzu duona")),

        // ---------- Statyba, namai, technika ir buitis ----------
        StoreBrand("DEPO", "depo.lt", "D", 0xFFFF6F00, aliases = listOf("depo diy", "depo")),
        StoreBrand("Senukai", "senukai.lt", "S", 0xFFFBC02D, onBrandColorHex = 0xFF111111, aliases = listOf("kesko senukai", "senukai", "kesko")),
        StoreBrand("Ermitažas", "ermitazas.lt", "E", 0xFF00897B, aliases = listOf("ermitazas")),
        StoreBrand("Moki-Veži", "mokivezi.lt", "MV", 0xFFE65100, aliases = listOf("moki-vezi", "moki vezi", "makveza")),
        StoreBrand("IKEA", "ikea.lt", "IK", 0xFF0058A3, aliases = listOf("ikea", "felit")),
        StoreBrand("JYSK", "jysk.lt", "JY", 0xFF153E7E, aliases = listOf("jysk baltic", "jysk")),
        StoreBrand("Pepco", "pepco.lt", "P", 0xFF0054A6, aliases = listOf("pepco")),
        StoreBrand("Sinsay", "sinsay.com", "SI", 0xFF212121, aliases = listOf("sinsay")),
        StoreBrand("Action", "action.com", "AC", 0xFF003399, aliases = listOf("action")),
        StoreBrand("Drogas", "drogas.lt", "DR", 0xFF009FE3, aliases = listOf("drogas")),
        StoreBrand("Eurokos", "eurokos.lt", "EK", 0xFFC2185B, aliases = listOf("eurokos", "kosmelita")),
        StoreBrand("Douglas", "douglas.lt", "DG", 0xFF00A99D, aliases = listOf("douglas")),
        StoreBrand("Topo Centras", "topocentras.lt", "TC", 0xFFE53935, aliases = listOf("topo centras", "topocentras", "topo grupe")),
        StoreBrand("Avitela", "avitela.lt", "AV", 0xFF1976D2, aliases = listOf("avitela")),
        StoreBrand("Elesen", "elesen.lt", "EL", 0xFF0288D1, aliases = listOf("elektromarkt", "elesen")),
        StoreBrand("Varlė", "varle.lt", "VR", 0xFF43A047, aliases = listOf("varle")),
        StoreBrand("Pigu.lt", "pigu.lt", "PG", 0xFF1E88E5, aliases = listOf("pigu.lt", "pigu")),
        StoreBrand("1a.lt", "1a.lt", "1A", 0xFFD81B60, aliases = listOf("1a.lt", "1a lt")),
        StoreBrand("Kika", "kika.lt", "KK", 0xFF7CB342, aliases = listOf("kika group", "kika")),

        // ---------- Degalinės ir transportas ----------
        StoreBrand("Circle K", "circlek.lt", "CK", 0xFFD52B1E, aliases = listOf("circle k", "circlek", "statoil")),
        StoreBrand("Viada", "viada.lt", "VI", 0xFF005BAA, aliases = listOf("viada lt", "viada")),
        StoreBrand("Orlen", "orlen.lt", "OR", 0xFFC8102E, aliases = listOf("orlen baltics", "orlen lietuva", "orlen")),
        StoreBrand("Neste", "neste.lt", "NS", 0xFF007A33, aliases = listOf("neste lietuva", "neste")),
        StoreBrand("Baltic Petroleum", "balticpetroleum.lt", "BP", 0xFF003366, aliases = listOf("baltic petroleum", "balticpetroleum")),
        StoreBrand("EMSI", "emsi.lt", "EM", 0xFF1565C0, aliases = listOf("emsi")),
        StoreBrand("Alauša", "alausa.lt", "AL", 0xFF00695C, aliases = listOf("alausa")),
        StoreBrand("Jozita", "jozita.lt", "JZ", 0xFF2E7D32, aliases = listOf("jozita")),
        StoreBrand("Bolt", "bolt.eu", "B", 0xFF34D186, aliases = listOf("bolt operations", "bolt food", "bolt")),
        StoreBrand("LTG Link", "ltglink.lt", "LTG", 0xFF0033A0, aliases = listOf("lietuvos gelezinkeliai", "ltg link")),

        // ---------- Vaistinės ir sveikata ----------
        StoreBrand("Eurovaistinė", "eurovaistine.lt", "EV", 0xFF00A651, aliases = listOf("eurovaistine", "euroapotheca")),
        StoreBrand("Gintarinė vaistinė", "gintarine.lt", "GV", 0xFF00897B, aliases = listOf("gintarine vaistine", "gintarine", "limedika")),
        StoreBrand("Camelia", "camelia.lt", "CM", 0xFF2E7D32, aliases = listOf("nemuno vaistine", "camelia")),
        StoreBrand("Benu", "benu.lt", "BN", 0xFF007A3E, aliases = listOf("benu vaistine", "tamro", "benu")),
        StoreBrand("Norfos vaistinė", "norfosvaistine.lt", "NV", 0xFF388E3C, aliases = listOf("norfos vaistine")),

        // ---------- Apranga, sportas ir knygos ----------
        StoreBrand("H&M", "hm.com", "H&M", 0xFFCC071E, aliases = listOf("hennes", "mauritz", "h&m")),
        StoreBrand("Zara", "zara.com", "Z", 0xFF1C1C1C, aliases = listOf("zara home", "zara")),
        StoreBrand("Reserved", "reserved.com", "RE", 0xFF212121, aliases = listOf("reserved")),
        StoreBrand("Sportland", "sportland.lt", "SL", 0xFFE53935, aliases = listOf("sportland")),
        StoreBrand("Decathlon", "decathlon.lt", "DC", 0xFF0082C3, aliases = listOf("decathlon")),
        StoreBrand("Deichmann", "deichmann.com", "DM", 0xFF006837, aliases = listOf("deichmann")),
        StoreBrand("Pegasas", "pegasas.lt", "PG", 0xFF6A1B9A, aliases = listOf("knygynas pegasas", "pegasas")),
        StoreBrand("Vaga", "vaga.lt", "VG", 0xFFC62828, aliases = listOf("vaga")),

        // ---------- Kavinės, maistas ir pramogos ----------
        StoreBrand("Caffeine", "caffeine.lt", "CF", 0xFF3E2723, aliases = listOf("caffeine lt", "coffee inn", "caffeine")),
        StoreBrand("Narvesen", "narvesen.lt", "NV", 0xFF0055A5, aliases = listOf("reitan convenience", "narvesen")),
        StoreBrand("Vero Cafe", "verocafe.lt", "VC", 0xFF4E342E, aliases = listOf("vero cafe", "verocafe")),
        StoreBrand("McDonald's", "mcdonalds.lt", "Mc", 0xFFDA291C, aliases = listOf("premier restaurants", "mcdonald")),
        StoreBrand("Hesburger", "hesburger.lt", "HB", 0xFFC62828, aliases = listOf("hesburger")),
        StoreBrand("KFC", "kfc.lt", "KFC", 0xFFA3080C, aliases = listOf("kentucky fried chicken", "kfc")),
        StoreBrand("Wolt", "wolt.com", "W", 0xFF009DE0, aliases = listOf("wolt")),
        StoreBrand("Čili Pizza", "cili.lt", "ČP", 0xFFD32F2F, aliases = listOf("cili pizza", "cili pica", "cili")),
        StoreBrand("Forum Cinemas", "forumcinemas.lt", "FC", 0xFFF9A825, onBrandColorHex = 0xFF111111, aliases = listOf("forum cinemas")),

        // ---------- Komunalinės, ryšys ir siuntos ----------
        StoreBrand("Ignitis", "ignitis.lt", "IG", 0xFF00A86B, aliases = listOf("energijos skirstymo", "ignitis", "eso")),
        StoreBrand("Enefit", "enefit.lt", "EN", 0xFF008C45, aliases = listOf("enefit")),
        StoreBrand("Elektrum", "elektrum.lt", "EL", 0xFFF57C00, aliases = listOf("elektrum")),
        StoreBrand("Telia", "telia.lt", "T", 0xFF990AE3, aliases = listOf("telia lietuva", "telia")),
        StoreBrand("Bitė", "bite.lt", "B", 0xFF00A651, aliases = listOf("bite lietuva", "bite")),
        StoreBrand("Tele2", "tele2.lt", "T2", 0xFF1A1A1A, aliases = listOf("tele2")),
        StoreBrand("Omniva", "omniva.lt", "OM", 0xFFF26522, aliases = listOf("omniva")),
        StoreBrand("LP Express", "lpexpress.lt", "LP", 0xFFFBC02D, onBrandColorHex = 0xFF111111, aliases = listOf("lietuvos pastas", "lp express")),
        StoreBrand("DPD", "dpd.com", "DPD", 0xFFDC0032, aliases = listOf("dpd"))
    )

    private data class AliasEntry(
        val alias: String,
        val brand: StoreBrand,
        val boundaryRegex: Regex
    )

    // Ilgesni aliasai tikrinami pirmi, kad pvz. „Norfos vaistinė“ laimėtų prieš „Norfa“, o „IKI Express“ prieš „IKI“.
    private val sortedAliases: List<AliasEntry> = brands
        .flatMap { brand ->
            brand.aliases.map { rawAlias ->
                val norm = normalizeForMatching(rawAlias)
                val escaped = Regex.escape(norm)
                AliasEntry(
                    alias = norm,
                    brand = brand,
                    boundaryRegex = Regex("""(?:^|[\s,./\-()])$escaped(?:$|[\s,./\-()])""")
                )
            }
        }
        .filter { it.alias.isNotBlank() }
        .sortedByDescending { it.alias.length }

    private val ikiBrand: StoreBrand by lazy {
        brands.first { it.canonicalName == "IKI" }
    }

    /**
     * Normalizuoja parduotuvės pavadinimą (mažosios raidės, pašalina lietuviškus diakritikus,
     * juridines formas UAB/MB/AB/IĮ/VŠĮ ir kabutes) ir suranda geriausią atitikmenį.
     */
    fun resolve(rawStoreName: String?): StoreBrand? {
        if (rawStoreName.isNullOrBlank()) return null
        val normalized = normalizeForMatching(rawStoreName)
        if (normalized.isBlank()) return null

        // 1) Tikslus atitikimas arba atitikimas su žodžio ribomis (prioritetas ilgesniems aliasams)
        for (entry in sortedAliases) {
            if (normalized == entry.alias || entry.boundaryRegex.containsMatchIn(normalized)) {
                return entry.brand
            }
        }

        // 1b) Speciali apsauga trumpam „IKI“ pavadinimui, kad lietuviškas prielinksnis „iki“
        // (pvz., „Kavinė iki ryto“) nebūtų klaidingai priskirtas IKI tinklui.
        if (normalized == "iki" ||
            normalized.startsWith("iki ") ||
            normalized.startsWith("iki-") ||
            normalized.startsWith("parduotuve iki") ||
            normalized.startsWith("pc iki")
        ) {
            return ikiBrand
        }

        // 2) Saugus dalinis atitikimas tik ilgesniems (>= 6 simbolių) aliasams (pvz., OCR sulieti „MAXIMALT“, „EUROVAISTINE24“)
        for (entry in sortedAliases) {
            if (entry.alias.length >= 6 && normalized.contains(entry.alias)) {
                return entry.brand
            }
        }

        return null
    }

    /**
     * Grąžina suvienodintą tinklo pavadinimą (pvz., „UAB Palink“ -> „IKI“) statistikos grupavimui,
     * nekeičiant originalių įrašų Room duomenų bazėje.
     */
    fun canonicalDisplayName(rawStoreName: String?): String {
        return resolve(rawStoreName)?.canonicalName
            ?: rawStoreName?.trim().orEmpty().ifBlank { "Parduotuvė" }
    }

    internal fun normalizeForMatching(raw: String): String {
        val noDiacritics = stripLithuanianDiacritics(raw.lowercase(Locale.ROOT))
        return noDiacritics
            .replace("\"", " ")
            .replace("„", " ")
            .replace("“", " ")
            .replace("'", " ")
            .replace("`", " ")
            .replace(Regex("""\b(uab|mb|ab|ii|vsi)\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun stripLithuanianDiacritics(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(
                when (ch) {
                    'ą' -> 'a'
                    'č' -> 'c'
                    'ę', 'ė' -> 'e'
                    'į' -> 'i'
                    'š' -> 's'
                    'ų', 'ū' -> 'u'
                    'ž' -> 'z'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }
}
