package com.example.pesatrack.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.pesatrack.PesaTrackApp
import com.example.pesatrack.util.BudgetNotificationHelper
import kotlinx.coroutines.flow.firstOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Worker that runs periodically to trigger the end-of-month financial health audit.
 */
class MonthlyAuditWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PesaTrackApp ?: return Result.success()
        val repo = app.repository
        val prefs = app.userPreferences

        val activePeriod = repo.getActivePeriod().firstOrNull() ?: return Result.success()
        val transactions = repo.getTransactionsByPeriod(activePeriod.id).firstOrNull() ?: emptyList()
        val currency = prefs.currencyCodeFlow.firstOrNull() ?: "KES"

        val totalIncome = transactions.filter { it.type == "INCOME" }.sumOf { it.amount }
        val totalExpense = transactions.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        val netSavings = totalIncome - totalExpense

        val monthName = SimpleDateFormat("MMMM", Locale.getDefault()).format(Date())

        BudgetNotificationHelper.sendMonthlyAuditNotification(
            context = applicationContext,
            title = "📊 Your $monthName Financial Audit is Ready!",
            message = "Income: $currency ${String.format(Locale.US, "%,.0f", totalIncome)} • Expenses: $currency ${String.format(Locale.US, "%,.0f", totalExpense)} • Net: $currency ${String.format(Locale.US, "%,.0f", netSavings)}. Tap to view your breakdown & download PDF."
        )

        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "PesaTrackMonthlyAuditWorker"

        /**
         * Schedules the worker to run periodic checks every 7 days (checks if it's the end of month).
         */
        fun schedule(context: Context) {
            val workRequest = PeriodicWorkRequestBuilder<MonthlyAuditWorker>(
                repeatInterval = 7,
                repeatIntervalTimeUnit = TimeUnit.DAYS
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
        }
    }
}
