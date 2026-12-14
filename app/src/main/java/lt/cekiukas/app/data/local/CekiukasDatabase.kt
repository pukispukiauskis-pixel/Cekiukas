package lt.cekiukas.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import lt.cekiukas.app.data.model.CategoryCatalog

@Database(
    entities = [
        ReceiptEntity::class,
        ReceiptItemEntity::class,
        IncomeEntity::class,
        RecurringEntryEntity::class,
        CategoryRuleEntity::class,
        CategoryEntity::class,
        InflationItemEntity::class,
        PendingReceiptEntity::class,
        ShoppingListItemEntity::class
    ],
    version = 11,
    exportSchema = false
)
abstract class CekiukasDatabase : RoomDatabase() {
    abstract fun receiptDao(): ReceiptDao
    abstract fun incomeDao(): IncomeDao
    abstract fun recurringEntryDao(): RecurringEntryDao
    abstract fun categoryRuleDao(): CategoryRuleDao
    abstract fun categoryDao(): CategoryDao
    abstract fun inflationItemDao(): InflationItemDao
    abstract fun pendingReceiptDao(): PendingReceiptDao
    abstract fun shoppingListDao(): ShoppingListDao

    companion object {
        @Volatile
        private var INSTANCE: CekiukasDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `incomes` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`amount` REAL NOT NULL, " +
                        "`dateIso` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `discountSaved` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `loyaltyUsed` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `loyaltyEarned` REAL NOT NULL DEFAULT 0.0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recurring_entries` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`amount` REAL NOT NULL, " +
                        "`isIncome` INTEGER NOT NULL, " +
                        "`dayOfMonth` INTEGER NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `category_rules` (" +
                        "`normalizedName` TEXT NOT NULL, " +
                        "`originalName` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`subcategory` TEXT NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`normalizedName`))"
                )
            }
        }

        /**
         * v3 -> v4: sukuria `categories` lentelę dinaminėms kategorijoms ir subkategorijoms
         * ir iškart užpildo numatytąsias kategorijas bei subkategorijas, kad niekas nenutrūktų.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `categories` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`iconKey` TEXT NOT NULL, " +
                        "`colorHex` INTEGER NOT NULL, " +
                        "`parentId` INTEGER, " +
                        "`monthlyLimit` REAL, " +
                        "`isSystem` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_parentId` ON `categories` (`parentId`)")

                // Seed all default main categories and subcategories directly during migration
                var nextId = 1L
                for (seed in CategoryCatalog.defaultSeeds) {
                    val parentId = nextId++
                    db.execSQL(
                        "INSERT INTO `categories` (`id`, `name`, `iconKey`, `colorHex`, `parentId`, `monthlyLimit`, `isSystem`) " +
                            "VALUES (?, ?, ?, ?, NULL, NULL, 1)",
                        arrayOf<Any?>(parentId, seed.name, seed.iconKey, seed.colorHex)
                    )
                    for (subName in seed.subcategories) {
                        val subId = nextId++
                        db.execSQL(
                            "INSERT INTO `categories` (`id`, `name`, `iconKey`, `colorHex`, `parentId`, `monthlyLimit`, `isSystem`) " +
                                "VALUES (?, ?, ?, ?, ?, NULL, 1)",
                            arrayOf<Any?>(subId, subName, seed.iconKey, seed.colorHex, parentId)
                        )
                    }
                }
            }
        }

        /**
         * v4 -> v5: sukuria `inflation_items` lentelę asmeniniam infliacijos krepšeliui.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `inflation_items` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`basePrice` REAL NOT NULL, " +
                        "`currentPrice` REAL NOT NULL, " +
                        "`monthlyQuantity` REAL NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL)"
                )
            }
        }

        /**
         * v5 -> v6: prideda neprivalomus bendrinio pavadinimo ir vieneto kainos laukus `receipt_items` lentelėje
         * „Lentyna“ kainų kreivių statistikai (nekeičiant esamų įrašų).
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `receipt_items` ADD COLUMN `genericName` TEXT")
                db.execSQL("ALTER TABLE `receipt_items` ADD COLUMN `packageSize` REAL")
                db.execSQL("ALTER TABLE `receipt_items` ADD COLUMN `baseUnit` TEXT")
                db.execSQL("ALTER TABLE `receipt_items` ADD COLUMN `normalizedPrice` REAL")
            }
        }

        /**
         * v6 -> v7: prideda garantijų seifo (`isWarranty`, `warrantyMonths`, `warrantyImagePath`)
         * ir taromato (`depositAmount`) laukus į `receipts` bei sukuria `pending_receipts` lentelę
         * offline čekių eilei.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `isWarranty` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `warrantyMonths` INTEGER")
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `warrantyImagePath` TEXT")
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `depositAmount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pending_receipts` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`filePath` TEXT NOT NULL, " +
                        "`mimeType` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`errorMessage` TEXT)"
                )
            }
        }

        /**
         * v7 -> v8: prideda neprivalomą `specificName` stulpelį `receipt_items` lentelėje,
         * kad „Lentyna“ galėtų grupuoti kainų kreives pagal konkrečią prekę (gamintojas + rūšis).
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `receipt_items` ADD COLUMN `specificName` TEXT")
            }
        }

        /**
         * v8 -> v9: sukuria `shopping_list_items` lentelę pirkinių sąrašui su orientacine kaina
         * ir pigiausia parduotuve (neliečiant jokių esamų čekių duomenų).
         */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `shopping_list_items` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`quantity` REAL NOT NULL, " +
                        "`estimatedPrice` REAL, " +
                        "`cheapestStore` TEXT, " +
                        "`isChecked` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
            }
        }

        /**
         * v9 -> v10: prideda `isWithoutReceipt` ir `attachmentImagePath` laukus `receipts` lentelėje
         * funkcijai „Išlaida be čekio“ su pasirenkama JPEG nuotrauka (be duomenų praradimo).
         */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `isWithoutReceipt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `attachmentImagePath` TEXT")
            }
        }

        /**
         * v10 -> v11: prideda `warrantyNotified` lauką `receipts` lentelėje,
         * kad lokalus garantijos priminimas būtų parodytas tik vieną kartą (be duomenų praradimo).
         */
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `receipts` ADD COLUMN `warrantyNotified` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): CekiukasDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CekiukasDatabase::class.java,
                    "cekiukas.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
