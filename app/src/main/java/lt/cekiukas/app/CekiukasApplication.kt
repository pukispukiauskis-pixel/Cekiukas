package lt.cekiukas.app

import android.app.Application
import lt.cekiukas.app.data.backup.BackupExportService
import lt.cekiukas.app.data.backup.ExternalImportParser
import lt.cekiukas.app.data.local.CekiukasDatabase
import lt.cekiukas.app.data.local.SecurePreferences
import lt.cekiukas.app.data.remote.AppUpdateService
import lt.cekiukas.app.data.remote.GeminiReceiptService
import lt.cekiukas.app.data.repository.ReceiptRepository

class CekiukasApplication : Application() {

    lateinit var database: CekiukasDatabase
        private set

    lateinit var securePreferences: SecurePreferences
        private set

    lateinit var receiptRepository: ReceiptRepository
        private set

    lateinit var geminiReceiptService: GeminiReceiptService
        private set

    lateinit var appUpdateService: AppUpdateService
        private set

    lateinit var backupExportService: BackupExportService
        private set

    lateinit var externalImportParser: ExternalImportParser
        private set

    override fun onCreate() {
        super.onCreate()
        database = CekiukasDatabase.getInstance(this)
        securePreferences = SecurePreferences(this)
        receiptRepository = ReceiptRepository(
            receiptDao = database.receiptDao(),
            incomeDao = database.incomeDao(),
            recurringEntryDao = database.recurringEntryDao(),
            categoryRuleDao = database.categoryRuleDao(),
            categoryDao = database.categoryDao(),
            inflationItemDao = database.inflationItemDao(),
            pendingReceiptDao = database.pendingReceiptDao(),
            shoppingListDao = database.shoppingListDao(),
            context = this
        )
        geminiReceiptService = GeminiReceiptService(
            context = this,
            securePreferences = securePreferences,
            receiptsImageDir = receiptRepository.getReceiptsImageDir(),
            categoriesProvider = { receiptRepository.getCategoryTree() }
        )
        appUpdateService = AppUpdateService(this)
        backupExportService = BackupExportService(
            context = this,
            database = database,
            securePreferences = securePreferences
        )
        externalImportParser = ExternalImportParser(
            backupExportService = backupExportService,
            database = database
        )
    }
}
