package lt.cekiukas.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import lt.cekiukas.app.data.backup.BackupExportService
import lt.cekiukas.app.data.backup.ExternalImportParser
import lt.cekiukas.app.data.local.CekiukasDatabase
import lt.cekiukas.app.data.local.SecurePreferences
import lt.cekiukas.app.data.remote.AppUpdateService
import lt.cekiukas.app.data.remote.GeminiReceiptService
import lt.cekiukas.app.data.repository.ReceiptRepository
import java.io.File

class CekiukasApplication : Application(), ImageLoaderFactory {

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

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "store_logo_cache"))
                    .maxSizeBytes(25L * 1024L * 1024L)
                    .build()
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }
}
