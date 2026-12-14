package lt.cekiukas.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lt.cekiukas.app.data.local.AppThemeMode
import lt.cekiukas.app.ui.CekiukasApp
import lt.cekiukas.app.ui.CekiukasViewModel
import lt.cekiukas.app.ui.theme.CekiukasTheme
import lt.cekiukas.app.widget.CekiukasAppWidgetProvider

class MainActivity : ComponentActivity() {

    private val pendingWidgetAction = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractWidgetAction(intent)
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
                CekiukasApp(
                    viewModel = viewModel,
                    pendingWidgetAction = pendingWidgetAction.value,
                    onWidgetActionConsumed = { pendingWidgetAction.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractWidgetAction(intent)
    }

    private fun extractWidgetAction(intent: Intent?) {
        val action = intent?.getStringExtra(CekiukasAppWidgetProvider.EXTRA_LAUNCH_ACTION)
        if (!action.isNullOrBlank()) {
            pendingWidgetAction.value = action
            intent.removeExtra(CekiukasAppWidgetProvider.EXTRA_LAUNCH_ACTION)
        }
    }
}
