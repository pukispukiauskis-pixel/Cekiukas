package lt.cekiukas.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import lt.cekiukas.app.MainActivity
import lt.cekiukas.app.R
import lt.cekiukas.app.data.local.CekiukasDatabase
import lt.cekiukas.app.data.local.SecurePreferences
import lt.cekiukas.app.ui.BudgetPeriods
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/**
 * Lengvas lokalus WorkManager darbuotojas (be jokių serverių, suderinamas su minSdk 26):
 * 1) Garantijų priminimas: likus <= 14 d. iki garantijos pabaigos parodo tylų pranešimą ir pažymi `warrantyNotified = true`.
 * 2) Biudžeto riba (85 %): kai šio ciklo/mėnesio išlaidos pirmą kartą perkopia 85 % biudžeto, parodo vienkartinį pranešimą.
 */
class CekiukasNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val prefs = SecurePreferences(context)
        val settings = prefs.settingsFlow.value
        if (!settings.notificationsEnabled) return Result.success()
        if (!CekiukasNotifications.hasNotificationPermission(context)) return Result.success()

        CekiukasNotifications.ensureChannels(context)

        val db = CekiukasDatabase.getInstance(context)
        val receiptDao = db.receiptDao()
        val incomeDao = db.incomeDao()
        val receipts = receiptDao.getAllReceiptsWithItems()
        val incomes = incomeDao.getAll()
        val today = LocalDate.now()

        // 1) Garantijų priminimas (likus 14 d. ar mažiau, vienkartinis)
        for (entry in receipts) {
            val r = entry.receipt
            if (!r.isWarranty || r.warrantyNotified) continue
            val months = r.warrantyMonths ?: continue
            val purchaseDate = runCatching { LocalDate.parse(r.dateIso) }.getOrNull() ?: continue
            val expiresAt = purchaseDate.plusMonths(months.toLong())
            val daysLeft = ChronoUnit.DAYS.between(today, expiresAt).toInt()
            if (daysLeft in 0..14) {
                val productHint = entry.items.firstOrNull()?.name?.trim()?.takeIf { it.isNotBlank() }
                val label = if (productHint != null && !productHint.equals(r.storeName, ignoreCase = true)) {
                    "${r.storeName} / $productHint"
                } else {
                    r.storeName
                }
                val title = "Garantijos priminimas"
                val body = if (daysLeft == 0) {
                    "Šiandien baigiasi garantija: $label"
                } else {
                    "Po $daysLeft d. baigiasi garantija: $label"
                }
                CekiukasNotifications.showSilentNotification(
                    context = context,
                    notificationId = 5000 + (r.id.toInt() and 0x7FFF),
                    title = title,
                    message = body
                )
                receiptDao.markWarrantyNotified(r.id)
            }
        }

        // 2) Biudžeto riba (85 %, vienkartinis tam pačiam ciklui)
        val startDay = settings.periodStartDay
        val anchor = BudgetPeriods.anchorMonthFor(today, startDay)
        val periodStart = BudgetPeriods.dateFor(anchor, startDay)
        val periodEnd = BudgetPeriods.endFor(anchor, startDay)
        val periodKey = "${periodStart}_${periodEnd}"

        if (prefs.getLastBudget85NotifiedPeriod() != periodKey) {
            fun spendVal(total: Double, loyaltyUsed: Double): Double =
                if (settings.includeLoyaltyInSpending) total + loyaltyUsed else total

            val spentInPeriod = receipts.sumOf { rwi ->
                val d = runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrNull()
                if (d != null && !d.isBefore(periodStart) && !d.isAfter(periodEnd)) {
                    spendVal(rwi.receipt.totalAmount, rwi.receipt.loyaltyUsed)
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
                    spendVal(rwi.receipt.totalAmount, rwi.receipt.loyaltyUsed)
                } else {
                    0.0
                }
            }
            val availableBudget = (incomeInPeriod + (priorIncomes - priorExpenses)).coerceAtLeast(0.0)
            // Atsarginis biudžetas iš kategorijų limitų sumos, jei pajamos neįvestos
            val effectiveBudget = if (availableBudget > 0.0) {
                availableBudget
            } else {
                settings.categoryLimits.values.filter { it > 0.0 }.sum()
            }

            if (effectiveBudget > 0.0 && (spentInPeriod / effectiveBudget) >= 0.85) {
                CekiukasNotifications.showBudgetNotification(
                    context = context,
                    notificationId = 6001,
                    title = "Biudžeto riba",
                    message = "Pasiekta 85 % mėnesio biudžeto (${Formatters.formatEur(spentInPeriod)} iš ${Formatters.formatEur(effectiveBudget)})"
                )
                prefs.setLastBudget85NotifiedPeriod(periodKey)
            }
        }

        return Result.success()
    }
}

object CekiukasNotifications {
    private const val CHANNEL_WARRANTY_SILENT = "cekiukas_warranty_silent"
    private const val CHANNEL_BUDGET_ALERTS = "cekiukas_budget_alerts"
    private const val PERIODIC_WORK_NAME = "cekiukas_local_notifications_periodic"
    private const val IMMEDIATE_WORK_NAME = "cekiukas_local_notifications_immediate"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val silentChannel = NotificationChannel(
            CHANNEL_WARRANTY_SILENT,
            "Garantijų priminimai",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Tylūs pranešimai apie besibaigiančias čekių garantijas"
            setSound(null, null)
            enableVibration(false)
        }
        val budgetChannel = NotificationChannel(
            CHANNEL_BUDGET_ALERTS,
            "Biudžeto pranešimai",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Vienkartinis pranešimas pasiekus 85 % mėnesio biudžeto"
        }
        manager.createNotificationChannel(silentChannel)
        manager.createNotificationChannel(budgetChannel)
    }

    fun schedulePeriodic(context: Context) {
        ensureChannels(context)
        val request = PeriodicWorkRequestBuilder<CekiukasNotificationWorker>(12, TimeUnit.HOURS).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun triggerImmediateCheck(context: Context) {
        val request = OneTimeWorkRequestBuilder<CekiukasNotificationWorker>().build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelAll(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        wm.cancelUniqueWork(PERIODIC_WORK_NAME)
        wm.cancelUniqueWork(IMMEDIATE_WORK_NAME)
    }

    fun showSilentNotification(context: Context, notificationId: Int, title: String, message: String) {
        if (!hasNotificationPermission(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_WARRANTY_SILENT)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notificationId, notification) }
    }

    fun showBudgetNotification(context: Context, notificationId: Int, title: String, message: String) {
        if (!hasNotificationPermission(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_BUDGET_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notificationId, notification) }
    }
}
