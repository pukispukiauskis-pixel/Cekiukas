package lt.cekiukas.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import lt.cekiukas.app.MainActivity
import lt.cekiukas.app.R
import lt.cekiukas.app.data.local.CekiukasDatabase
import lt.cekiukas.app.data.local.SecurePreferences
import lt.cekiukas.app.ui.BudgetPeriods
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate

/**
 * „Čekiukas“ Android darbalaukio valdiklis (suderinamas su minSdk 26).
 * Rodo šio ciklo likutį (arba išleistą sumą, jei biudžetas nenustatytas)
 * ir du greitus mygtukus: „Skenuoti čekį“ bei „Be čekio“.
 */
class CekiukasAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWidgetsInternal(appContext, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_LAUNCH_ACTION = "lt.cekiukas.app.EXTRA_WIDGET_ACTION"
        const val ACTION_SCAN = "ACTION_SCAN"
        const val ACTION_EXPENSE_NO_RECEIPT = "ACTION_EXPENSE_NO_RECEIPT"

        fun requestUpdate(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, CekiukasAppWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching {
                    updateWidgetsInternal(appContext, manager, ids)
                }
            }
        }

        private suspend fun updateWidgetsInternal(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val db = CekiukasDatabase.getInstance(context)
            val prefs = SecurePreferences(context)
            val settings = prefs.settingsFlow.value
            val startDay = settings.periodStartDay
            val today = LocalDate.now()
            val anchor = BudgetPeriods.anchorMonthFor(today, startDay)
            val periodStart = BudgetPeriods.dateFor(anchor, startDay)
            val periodEnd = BudgetPeriods.endFor(anchor, startDay)

            val receipts = db.receiptDao().getAllReceiptsWithItems()
            val incomes = db.incomeDao().getAll()

            fun receiptSpending(total: Double, loyaltyUsed: Double): Double =
                if (settings.includeLoyaltyInSpending) total + loyaltyUsed else total

            val spentInPeriod = receipts.sumOf { rwi ->
                val d = runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrNull()
                if (d != null && !d.isBefore(periodStart) && !d.isAfter(periodEnd)) {
                    receiptSpending(rwi.receipt.totalAmount, rwi.receipt.loyaltyUsed)
                } else {
                    0.0
                }
            }

            val incomeInPeriod = incomes.sumOf { inc ->
                val d = runCatching { LocalDate.parse(inc.dateIso) }.getOrNull()
                if (d != null && !d.isBefore(periodStart) && !d.isAfter(periodEnd)) inc.amount else 0.0
            }

            val priorIncomes = incomes.sumOf { inc ->
                val d = runCatching { LocalDate.parse(inc.dateIso) }.getOrNull()
                if (d != null && d.isBefore(periodStart)) inc.amount else 0.0
            }
            val priorExpenses = receipts.sumOf { rwi ->
                val d = runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrNull()
                if (d != null && d.isBefore(periodStart)) {
                    receiptSpending(rwi.receipt.totalAmount, rwi.receipt.loyaltyUsed)
                } else {
                    0.0
                }
            }
            val carryOver = priorIncomes - priorExpenses
            val hasAnyIncome = incomes.isNotEmpty()
            val remaining = incomeInPeriod + carryOver - spentInPeriod

            val (subtitleText, amountText, amountColor) = if (hasAnyIncome) {
                Triple(
                    "Liko iki ${Formatters.formatDayMonthLt(periodEnd)}",
                    Formatters.formatEur(remaining),
                    if (remaining < 0.0) Color.parseColor("#E57373") else Color.parseColor("#E8EDE9")
                )
            } else {
                Triple(
                    "Išleista šį ciklą",
                    Formatters.formatEur(spentInPeriod),
                    Color.parseColor("#E8EDE9")
                )
            }

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_cekiukas)
                views.setTextViewText(R.id.widget_subtitle, subtitleText)
                views.setTextViewText(R.id.widget_amount, amountText)
                views.setTextColor(R.id.widget_amount, amountColor)

                // Bakstelėjus kortelę – atidaro pagrindinį ekraną
                val openAppIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openAppPending = PendingIntent.getActivity(
                    context,
                    100 + appWidgetId,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_root, openAppPending)

                // Mygtukas „Skenuoti čekį“
                val scanIntent = Intent(context, MainActivity::class.java).apply {
                    action = "lt.cekiukas.app.WIDGET_SCAN"
                    putExtra(EXTRA_LAUNCH_ACTION, ACTION_SCAN)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val scanPending = PendingIntent.getActivity(
                    context,
                    200 + appWidgetId,
                    scanIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_btn_scan, scanPending)

                // Mygtukas „Be čekio“
                val noReceiptIntent = Intent(context, MainActivity::class.java).apply {
                    action = "lt.cekiukas.app.WIDGET_NO_RECEIPT"
                    putExtra(EXTRA_LAUNCH_ACTION, ACTION_EXPENSE_NO_RECEIPT)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val noReceiptPending = PendingIntent.getActivity(
                    context,
                    300 + appWidgetId,
                    noReceiptIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_btn_no_receipt, noReceiptPending)

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
