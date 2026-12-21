package lt.cekiukas.app.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.WineBar
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import lt.cekiukas.app.data.local.CategoryEntity
import lt.cekiukas.app.data.local.CategoryNode

data class CategorySeed(
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val subcategories: List<String>
)

data class CategoryDefinition(
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val icon: ImageVector,
    val subcategories: List<String>
) {
    val color: Color get() = Color(colorHex)
}

data class IconChoice(
    val key: String,
    val icon: ImageVector,
    val label: String
)

object CategoryCatalog {
    const val MAISTAS = "Maistas"
    const val GERIMAI = "Gėrimai"
    const val ALKOHOLIS = "Alkoholis"
    const val HIGIENA = "Higiena"
    const val BUITIS = "Buitis"
    const val VAIKAMS = "Vaikams"
    const val GYVUNAMS = "Gyvūnams"
    const val DRABUZIAI_IR_AVALYNE = "Drabužiai ir avalynė"
    const val DEGALAI = "Degalai"
    const val AUTOMOBILIS = "Automobilis"
    const val BUSTAS_IR_KOMUNALINES = "Būstas ir komunalinės"
    const val KURAS_IR_SILDYMAS = "Kuras / Šildymas"
    const val KAVINES_RESTORANAI = "Kavinės, restoranai, barai"
    const val APGYVENDINIMAS_IR_KELIONES = "Apgyvendinimas ir kelionės"
    const val TURGUS_UKININKAI = "Turgus / Ūkininkai"
    const val PASLAUGOS_IR_MEISTRAI = "Paslaugos ir meistrai"
    const val PRENUMERATOS_IR_RYSYS = "Prenumeratos ir ryšys"
    const val PRENUMERATOS = "Prenumeratos"
    const val SVEIKATA = "Sveikata"
    const val TRANSPORTAS = "Transportas"
    const val PRAMOGOS = "Pramogos"
    const val KITA = "Kita"

    val iconChoices: List<IconChoice> = listOf(
        IconChoice("shopping_cart", Icons.Default.ShoppingCart, "Vežimėlis"),
        IconChoice("restaurant", Icons.Default.Restaurant, "Maistas"),
        IconChoice("local_cafe", Icons.Default.LocalCafe, "Puodelis"),
        IconChoice("wine_bar", Icons.Default.WineBar, "Taurė"),
        IconChoice("spa", Icons.Default.Spa, "Lapelis"),
        IconChoice("kitchen", Icons.Default.Kitchen, "Buitis"),
        IconChoice("child_care", Icons.Default.ChildCare, "Vaikams"),
        IconChoice("pets", Icons.Default.Pets, "Letenėlė"),
        IconChoice("checkroom", Icons.Default.Checkroom, "Pakaba"),
        IconChoice("local_gas_station", Icons.Default.LocalGasStation, "Degalinė"),
        IconChoice("directions_car", Icons.Default.DirectionsCar, "Automobilis"),
        IconChoice("home", Icons.Default.Home, "Namai"),
        IconChoice("subscriptions", Icons.Default.Subscriptions, "Prenumeratos"),
        IconChoice("local_hospital", Icons.Default.LocalHospital, "Sveikata"),
        IconChoice("directions_bus", Icons.Default.DirectionsBus, "Transportas"),
        IconChoice("confirmation_number", Icons.Default.ConfirmationNumber, "Pramogos"),
        IconChoice("fitness_center", Icons.Default.FitnessCenter, "Sportas"),
        IconChoice("school", Icons.Default.School, "Mokslas"),
        IconChoice("flight", Icons.Default.Flight, "Kelionės"),
        IconChoice("computer", Icons.Default.Computer, "Technika"),
        IconChoice("card_giftcard", Icons.Default.CardGiftcard, "Dovanos"),
        IconChoice("build", Icons.Default.Build, "Remontas"),
        IconChoice("local_florist", Icons.Default.LocalFlorist, "Sodas"),
        IconChoice("music_note", Icons.Default.MusicNote, "Muzika"),
        IconChoice("bolt", Icons.Default.Bolt, "Elektra"),
        IconChoice("local_fire_department", Icons.Default.LocalFireDepartment, "Šildymas"),
        IconChoice("savings", Icons.Default.Savings, "Taupymas"),
        IconChoice("star", Icons.Default.Star, "Žvaigždė"),
        IconChoice("more_horiz", Icons.Default.MoreHoriz, "Kita")
    )

    private val iconsByKey: Map<String, ImageVector> = iconChoices.associate { it.key to it.icon }

    val colorPalette: List<Long> = listOf(
        0xFF56C271, // žalia
        0xFF7BD8A8, // mėtinė
        0xFF26A69A, // turkio žalia
        0xFF26C6DA, // žydra turkio
        0xFF42A5F5, // mėlyna
        0xFF5C9CE6, // švelniai mėlyna
        0xFF3949AB, // tamsiai mėlyna
        0xFF7E57C2, // giliai violetinė
        0xFFAB47BC, // violetinė
        0xFFE91E63, // avietinė
        0xFFEC407A, // rožinė
        0xFFEF5350, // raudona
        0xFFE57373, // koralinė
        0xFFFFA726, // oranžinė
        0xFFEBB44B, // gintarinė
        0xFF9CCC65, // salotinė
        0xFF8D6E63, // ruda
        0xFF90A4AE  // pilka
    )

    fun iconForKey(iconKey: String): ImageVector =
        iconsByKey[iconKey] ?: Icons.Default.Category

    val defaultSeeds: List<CategorySeed> = listOf(
        CategorySeed(
            name = MAISTAS,
            iconKey = "shopping_cart",
            colorHex = 0xFF56C271,
            subcategories = listOf(
                "Pieno produktai",
                "Daržovės ir vaisiai",
                "Mėsa ir žuvis",
                "Kepiniai",
                "Saldumynai",
                "Bakalėja",
                "Šaldyti produktai",
                "Kita (maistas)"
            )
        ),
        CategorySeed(
            name = GERIMAI,
            iconKey = "local_cafe",
            colorHex = 0xFF42A5F5,
            subcategories = listOf("Vanduo", "Kava ir arbata", "Sultys ir gaivieji", "Gėrimai")
        ),
        CategorySeed(
            name = ALKOHOLIS,
            iconKey = "wine_bar",
            colorHex = 0xFFAB47BC,
            subcategories = listOf("Alus ir sidras", "Vynas", "Stiprieji gėrimai", "Kita (alkoholis)")
        ),
        CategorySeed(
            name = HIGIENA,
            iconKey = "spa",
            colorHex = 0xFF26C6DA,
            subcategories = listOf("Kūno ir plaukų priežiūra", "Burnos higiena", "Kosmetika", "Popieriaus gaminiai", "Kita (higiena)")
        ),
        CategorySeed(
            name = BUITIS,
            iconKey = "kitchen",
            colorHex = 0xFFFFA726,
            subcategories = listOf("Valymo priemonės", "Skalbimo priemonės", "Namų apyvoka", "Remontas ir sodas", "Buitis")
        ),
        CategorySeed(
            name = VAIKAMS,
            iconKey = "child_care",
            colorHex = 0xFFEC407A,
            subcategories = listOf("Sauskelnės ir priežiūra", "Žaislai ir knygos", "Mokyklai ir darželiui", "Vaikų maistas", "Kita (vaikams)")
        ),
        CategorySeed(
            name = GYVUNAMS,
            iconKey = "pets",
            colorHex = 0xFF8D6E63,
            subcategories = listOf("Gyvūnų maistas", "Kraikas ir priežiūra", "Veterinarija", "Kita (gyvūnams)")
        ),
        CategorySeed(
            name = DRABUZIAI_IR_AVALYNE,
            iconKey = "checkroom",
            colorHex = 0xFF5C9CE6,
            subcategories = listOf("Drabužiai", "Avalynė", "Aksesuarai", "Kita (drabužiai)")
        ),
        CategorySeed(
            name = DEGALAI,
            iconKey = "local_gas_station",
            colorHex = 0xFF90A4AE,
            subcategories = listOf("Benzinas", "Dyzelinas", "Dujos (LPG)", "Elektromobilio įkrovimas", "Kita (degalai)")
        ),
        CategorySeed(
            name = AUTOMOBILIS,
            iconKey = "directions_car",
            colorHex = 0xFF9CCC65,
            subcategories = listOf("Remontas ir servisas", "Detalės ir skysčiai", "Plovykla", "Draudimas ir TA", "Kita (automobilis)")
        ),
        CategorySeed(
            name = BUSTAS_IR_KOMUNALINES,
            iconKey = "home",
            colorHex = 0xFFA1887F,
            subcategories = listOf(
                "Elektra",
                "Šildymas",
                "Vanduo",
                "Dujos",
                "Malkos",
                "Durpės",
                "Anglis",
                "Telefonas",
                "Internetas ir ryšys",
                "Atliekos",
                "Nuoma ir administravimas",
                "Kita (būstas)"
            )
        ),
        CategorySeed(
            name = KURAS_IR_SILDYMAS,
            iconKey = "local_fire_department",
            colorHex = 0xFFE67E22,
            subcategories = listOf(
                "Malkos",
                "Briketai / Durpės",
                "Anglis",
                "Granulės",
                "Šildymas",
                "Kita (šildymas)"
            )
        ),
        CategorySeed(
            name = KAVINES_RESTORANAI,
            iconKey = "restaurant",
            colorHex = 0xFFFF7043,
            subcategories = listOf(
                "Kavinė",
                "Restoranas",
                "Baras",
                "Greitas maistas",
                "Kita (kavinės)"
            )
        ),
        CategorySeed(
            name = APGYVENDINIMAS_IR_KELIONES,
            iconKey = "flight",
            colorHex = 0xFF5C9CE6,
            subcategories = listOf(
                "Viešbutis ir nakvynė",
                "Bilietai",
                "Kelionės išlaidos",
                "Kita (kelionės)"
            )
        ),
        CategorySeed(
            name = TURGUS_UKININKAI,
            iconKey = "local_florist",
            colorHex = 0xFF66BB6A,
            subcategories = listOf(
                "Daržovės ir vaisiai",
                "Mėsa ir žuvis",
                "Pieno produktai",
                "Medus ir uogos",
                "Kita (turgus)"
            )
        ),
        CategorySeed(
            name = PASLAUGOS_IR_MEISTRAI,
            iconKey = "build",
            colorHex = 0xFF78909C,
            subcategories = listOf(
                "Kirpykla ir grožis",
                "Remontas ir meistrai",
                "Valymas ir priežiūra",
                "Kitos paslaugos"
            )
        ),
        CategorySeed(
            name = PRENUMERATOS_IR_RYSYS,
            iconKey = "subscriptions",
            colorHex = 0xFFE91E63,
            subcategories = listOf(
                "Telefonas ir ryšys",
                "Srautinės paslaugos",
                "Programėlės ir debesija",
                "Narystės",
                "Kita (prenumeratos)"
            )
        ),
        CategorySeed(
            name = PRENUMERATOS,
            iconKey = "subscriptions",
            colorHex = 0xFFE91E63,
            subcategories = listOf("Srautinės paslaugos", "Programėlės ir debesija", "Narystės", "Kita (prenumeratos)")
        ),
        CategorySeed(
            name = SVEIKATA,
            iconKey = "local_hospital",
            colorHex = 0xFFEF5350,
            subcategories = listOf("Vaistai", "Vitaminai ir papildai", "Medicinos paslaugos", "Kita (sveikata)")
        ),
        CategorySeed(
            name = TRANSPORTAS,
            iconKey = "directions_bus",
            colorHex = 0xFF3949AB,
            subcategories = listOf("Viešasis transportas", "Taksi ir pavėžėjimas", "Parkavimas", "Kelionės bilietai", "Kita (transportas)")
        ),
        CategorySeed(
            name = PRAMOGOS,
            iconKey = "confirmation_number",
            colorHex = 0xFF26A69A,
            subcategories = listOf("Kavinės ir restoranai", "Kinas ir renginiai", "Knygos ir hobis", "Kelionės ir laisvalaikis", "Kita (pramogos)")
        ),
        CategorySeed(
            name = KITA,
            iconKey = "more_horiz",
            colorHex = 0xFF78909C,
            subcategories = listOf("Elektronika", "Dovanos", "Paslaugos", "Kita")
        )
    )

    private val defaultDefinitions: List<CategoryDefinition> = defaultSeeds.map { seed ->
        CategoryDefinition(
            name = seed.name,
            iconKey = seed.iconKey,
            colorHex = seed.colorHex,
            icon = iconForKey(seed.iconKey),
            subcategories = seed.subcategories
        )
    }

    @Volatile
    private var liveCategories: List<CategoryDefinition> = defaultDefinitions

    val categories: List<CategoryDefinition>
        get() = liveCategories

    val categoryNames: List<String>
        get() = liveCategories.map { it.name }

    /**
     * Dinamiškai sinchronizuoja aktyvų katalogą iš Room DB `categories` lentelės.
     */
    fun syncFromDatabase(tree: List<CategoryNode>) {
        if (tree.isEmpty()) return
        liveCategories = tree.map { node ->
            val subs = node.subcategories.map { it.name }.ifEmpty { listOf("Kita") }
            CategoryDefinition(
                name = node.category.name,
                iconKey = node.category.iconKey,
                colorHex = node.category.colorHex,
                icon = iconForKey(node.category.iconKey),
                subcategories = subs
            )
        }
    }

    fun buildTree(flat: List<CategoryEntity>): List<CategoryNode> {
        val mains = flat.filter { it.parentId == null }
        val subsByParent = flat.filter { it.parentId != null }.groupBy { it.parentId }
        return mains.map { main ->
            CategoryNode(
                category = main,
                subcategories = subsByParent[main.id].orEmpty()
            )
        }
    }

    private val basketColors = mapOf(
        "Gėrimai" to Color(0xFF42A5F5),
        "Mėsa ir žuvis" to Color(0xFFE57373),
        "Daržovės ir vaisiai" to Color(0xFF66BB6A),
        "Pieno produktai" to Color(0xFF4DD0E1),
        "Kepiniai" to Color(0xFFEBB44B),
        "Saldumynai" to Color(0xFFEC407A),
        "Bakalėja" to Color(0xFF9CCC65),
        "Buitis" to Color(0xFFFFA726),
        "Higiena" to Color(0xFF26C6DA),
        "Kita (krepšelis)" to Color(0xFF90A4AE)
    )

    fun basketGroupColor(groupName: String): Color =
        basketColors[groupName] ?: colorFor(groupName)

    fun resolveBasketGroup(category: String, subcategory: String): String? {
        val cat = normalizeCategory(category)
        val sub = subcategory.trim().lowercase()
        return when (cat) {
            GERIMAI -> "Gėrimai"
            BUITIS -> "Buitis"
            HIGIENA -> "Higiena"
            MAISTAS -> when {
                sub.contains("mės") || sub.contains("mes") || sub.contains("žuv") || sub.contains("zuv") -> "Mėsa ir žuvis"
                sub.contains("darž") || sub.contains("darz") || sub.contains("vais") -> "Daržovės ir vaisiai"
                sub.contains("pien") -> "Pieno produktai"
                sub.contains("kepin") || sub.contains("duon") -> "Kepiniai"
                sub.contains("sald") || sub.contains("užkand") || sub.contains("uzkand") -> "Saldumynai"
                sub.contains("bakal") || sub.contains("kruop") || sub.contains("šald") || sub.contains("saldyt") -> "Bakalėja"
                else -> "Kita (krepšelis)"
            }
            else -> null
        }
    }

    fun definitionFor(category: String): CategoryDefinition {
        val normalized = normalizeCategory(category)
        return liveCategories.firstOrNull { it.name.equals(normalized, ignoreCase = true) }
            ?: defaultDefinitions.firstOrNull { it.name.equals(normalized, ignoreCase = true) }
            ?: liveCategories.lastOrNull()
            ?: defaultDefinitions.last()
    }

    fun subcategoriesFor(category: String): List<String> =
        definitionFor(category).subcategories

    fun defaultSubcategoryFor(category: String): String =
        subcategoriesFor(category).lastOrNull() ?: "Kita"

    fun colorFor(category: String): Color = definitionFor(category).color

    fun iconFor(category: String): ImageVector = definitionFor(category).icon

    fun normalizeCategory(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return KITA

        // First: exact match against live Room categories (supports user-created categories!)
        liveCategories.firstOrNull { it.name.equals(cleaned, ignoreCase = true) }?.let { return it.name }

        // Legacy & fuzzy fallback
        val lower = cleaned.lowercase()
        val legacyMapped = when {
            lower.contains("maist") -> MAISTAS
            lower.contains("gėrim") || lower.contains("gerim") -> GERIMAI
            lower.contains("alkohol") -> ALKOHOLIS
            lower.contains("higien") || lower.contains("kosmet") -> HIGIENA
            lower.contains("buit") || lower == "namai ir buitis" -> BUITIS
            lower.contains("vaik") || lower.contains("kūdik") || lower.contains("kudik") -> VAIKAMS
            lower.contains("gyvūn") || lower.contains("gyvun") -> GYVUNAMS
            lower.contains("drabuž") || lower.contains("drabuz") || lower.contains("avalyn") || lower.contains("aprang") -> DRABUZIAI_IR_AVALYNE
            lower.contains("šild") || lower.contains("sild") || lower.contains("malk") || lower.contains("briket") || lower.contains("durp") -> KURAS_IR_SILDYMAS
            lower.contains("degal") || lower.contains("kur") -> DEGALAI
            lower.contains("automobil") -> AUTOMOBILIS
            lower.contains("būst") || lower.contains("bust") || lower.contains("komunal") || lower.contains("elektr") || lower.contains("atliek") || lower.contains("bendrij") -> BUSTAS_IR_KOMUNALINES
            lower.contains("kavin") || lower.contains("restoran") || lower.contains("bar") -> KAVINES_RESTORANAI
            lower.contains("apgyvend") || lower.contains("kelion") || lower.contains("viešbut") || lower.contains("viesbut") -> APGYVENDINIMAS_IR_KELIONES
            lower.contains("turg") || lower.contains("ūkinink") || lower.contains("ukinink") -> TURGUS_UKININKAI
            lower.contains("paslaug") || lower.contains("meistr") || lower.contains("kirpykl") -> PASLAUGOS_IR_MEISTRAI
            lower.contains("ryš") || lower.contains("rys") -> PRENUMERATOS_IR_RYSYS
            lower.contains("prenumer") -> PRENUMERATOS
            lower.contains("sveik") || lower.contains("vaist") || lower.contains("medic") -> SVEIKATA
            lower.contains("transport") -> TRANSPORTAS
            lower.contains("pramog") || lower.contains("kinas") -> PRAMOGOS
            else -> KITA
        }
        return liveCategories.firstOrNull { it.name.equals(legacyMapped, ignoreCase = true) }?.name ?: KITA
    }

    fun buildPromptTaxonomy(tree: List<CategoryNode>? = null): String {
        if (!tree.isNullOrEmpty()) {
            return tree.joinToString(separator = "\n") { node ->
                val subs = node.subcategories.map { it.name }.ifEmpty { listOf("Kita") }
                "- ${node.category.name}: ${subs.joinToString(", ")}"
            }
        }
        return liveCategories.joinToString(separator = "\n") { cat ->
            "- ${cat.name}: ${cat.subcategories.joinToString(", ")}"
        }
    }
}
