package lt.cekiukas.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lt.cekiukas.app.data.local.AppThemeMode
import lt.cekiukas.app.ui.CekiukasApp
import lt.cekiukas.app.ui.CekiukasViewModel
import lt.cekiukas.app.ui.theme.CekiukasTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val app = application as CekiukasApplication
        val factory = CekiukasViewModel.Factory(
            repository = app.receiptRepository,
            securePreferences = app.securePreferences,
            geminiReceiptService = app.geminiReceiptService,
            appUpdateService = app.appUpdateService,
            backupExportService = app.backupExportService,
            externalImportParser = app.externalImportParser
        )

        setContent {
            val viewModel: CekiukasViewModel = viewModel(factory = factory)
            val settings by viewModel.settingsFlow.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (settings.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> systemDark
            }

            LaunchedEffect(useDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            CekiukasTheme(
                themeMode = settings.themeMode,
                language = settings.language
            ) {
                CekiukasApp(viewModel = viewModel)
            }
        }
    }
}
