package lt.cekiukas.app.data.model

/**
 * Integruotas lietuviškų prekių žodynas automatiniam perskirstymui ir neatpažintų prekių paieškai.
 */
object ProductDictionary {

    private data class KeywordRule(
        val keywords: List<String>,
        val category: String,
        val subcategory: String
    )

    private val rules: List<KeywordRule> = listOf(
        // Alkoholis (tikrinti prieš gėrimus)
        KeywordRule(
            listOf("alus", "alaus", "vynas", "vyno", "sidras", "degtin", "viskis", "brend", "konjak", "romas", "džinas", "dzinas", "liker", "šampan", "sampan", "prosecco"),
            CategoryCatalog.ALKOHOLIS,
            "Alus ir sidras"
        ),
        // Gėrimai
        KeywordRule(
            listOf("vanduo", "vandens", "mineralin", "kava", "kavos", "arbata", "arbatos", "sultys", "sulčių", "gira", "kola", "cola", "fanta", "sprite", "limonad", "energetin", "gėrimas", "gerimas", "nektar"),
            CategoryCatalog.GERIMAI,
            "Sultys ir gaivieji gėrimai"
        ),
        // Vaikams
        KeywordRule(
            listOf("sauskeln", "pampers", "huggies", "kūdik", "kudik", "vaikišk", "vaikisk", "žaisl", "zaisl", "lego", "čiulptuk", "ciulptuk", "tyrel"),
            CategoryCatalog.VAIKAMS,
            "Kūdikių priežiūra ir sauskelnės"
        ),
        // Gyvūnams
        KeywordRule(
            listOf("šun", "sunu", "katėm", "katem", "kačių", "kaciu", "ėdal", "edal", "kraikas", "pašar", "pasar", "whiskas", "pedigree", "purina", "felix", "sheba"),
            CategoryCatalog.GYVUNAMS,
            "Gyvūnų maistas"
        ),
        // Higiena
        KeywordRule(
            listOf("šampūn", "sampun", "muilas", "muilo", "dušo žel", "duso zel", "dantų past", "dantu past", "šepetėl", "dezodor", "kremas", "tualet", "popier", "servetėl", "servetel", "skustuv", "higien", "įklot", "iklot"),
            CategoryCatalog.HIGIENA,
            "Kūno ir plaukų priežiūra"
        ),
        // Buitis
        KeywordRule(
            listOf("skalbik", "skalbim", "indų plov", "indu plov", "valikl", "fairy", "ariel", "persil", "lenor", "domestos", "kempin", "šiukšlių maiš", "siuksliu mais", "folij", "kepimo popier", "lemput", "baterij", "indai", "puodas", "keptuv"),
            CategoryCatalog.BUITIS,
            "Valymo ir skalbimo priemonės"
        ),
        // Degalai
        KeywordRule(
            listOf("benzinas", "dyzelin", "dyzel", "miles", "pro diesel", "dujos lpg", "autogas", "a95", "a98", "e95", "e98", "degal", "įkrovim", "ikrovim"),
            CategoryCatalog.DEGALAI,
            "Benzinas"
        ),
        // Automobilis
        KeywordRule(
            listOf("langų skyst", "langu skyst", "plovykl", "padang", "tepal", "alyva", "valytuv", "servis", "autodet", "adblue", "antifriz"),
            CategoryCatalog.AUTOMOBILIS,
            "Detalės ir skysčiai"
        ),
        // Sveikata
        KeywordRule(
            listOf("vaist", "ibuprof", "paracetam", "vitamin", "magnis", "omega", "pleistr", "bintas", "lašai", "lasai", "sirup", "tablet", "kapsul", "vaistin", "grip", "kosul", "nosies puršk"),
            CategoryCatalog.SVEIKATA,
            "Vaistai"
        ),
        // Drabužiai ir avalynė
        KeywordRule(
            listOf("kojin", "marškin", "marskin", "kelnės", "kelnes", "džins", "dzins", "striuk", "megztin", "batai", "batų", "sportbač", "kepur", "pirštin", "pirstin", "pėdkeln", "pedkeln"),
            CategoryCatalog.DRABUZIAI_IR_AVALYNE,
            "Drabužiai"
        ),
        // Būstas ir komunalinės
        KeywordRule(
            listOf("elektr", "šildym", "sildym", "komunal", "nuoma", "administrav", "atliekų tvark", "ignitis", "enefit", "elektrum", "vandenys", "internetas", "ryšio pasl"),
            CategoryCatalog.BUSTAS_IR_KOMUNALINES,
            "Elektra"
        ),
        // Prenumeratos
        KeywordRule(
            listOf("netflix", "spotify", "youtube", "icloud", "google one", "go3", "telia play", "prenumer", "naryst", "chatgpt", "audible"),
            CategoryCatalog.PRENUMERATOS,
            "Srautinės paslaugos"
        ),
        // Transportas
        KeywordRule(
            listOf("biliet", "bolt", "uber", "taksi", "parkav", "stovėjim", "stovejim", "autobus", "traukin", "judu", "žogas", "zogas", "viešasis"),
            CategoryCatalog.TRANSPORTAS,
            "Viešasis transportas"
        ),
        // Maistas (platus sąrašas)
        KeywordRule(
            listOf(
                "pienas", "pieno", "varšk", "varsk", "sūris", "suris", "sūrel", "surel", "sviest", "grietin", "jogurt", "kefyr", "kiaušin", "kiausin",
                "duona", "duonos", "baton", "bandel", "pyrag", "tort", "sausain", "šokolad", "sokolad", "saldain", "ledai", "ledų", "traškuč", "traskuc",
                "vištien", "vistien", "kiaulien", "jautien", "kalakut", "dešr", "desr", "kump", "farš", "fars", "lašiš", "lasis", "žuv", "zuv", "silk",
                "bulv", "mork", "svogūn", "svogun", "pomidor", "agurk", "kopūst", "kopust", "paprik", "salot", "obuol", "banan", "apelsin", "mandarin", "vynuog", "citrin", "uog", "avokad",
                "makaron", "ryž", "ryz", "grik", "aviž", "aviz", "milt", "cukr", "drusk", "aliej", "padaž", "padaz", "kečup", "majonez", "konserv", "koldūn", "koldun", "pic", "riešut", "riesut", "medus"
            ),
            CategoryCatalog.MAISTAS,
            "Kita (maistas)"
        )
    )

    fun normalizeProductKey(name: String): String {
        return name.trim().lowercase().replace(Regex("\\s+"), " ")
    }

    /**
     * Grąžina (category, subcategory) jei prekė atpažįstama pagal integruotą žodyną, arba null jei neatpažinta.
     */
    fun lookup(itemName: String): Pair<String, String>? {
        val lower = itemName.trim().lowercase()
        if (lower.isBlank()) return null
        val matched = rules.firstOrNull { rule ->
            rule.keywords.any { kw -> lower.contains(kw) }
        } ?: return null
        return matched.category to matched.subcategory
    }
}
