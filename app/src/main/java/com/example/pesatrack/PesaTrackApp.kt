package com.example.pesatrack

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.work.*
import com.example.pesatrack.data.local.database.AppDatabase
import com.example.pesatrack.data.preferences.UserPreferencesManager
import com.example.pesatrack.data.repository.FinanceRepository
import com.example.pesatrack.util.AppLockManager
import com.example.pesatrack.util.VoiceReaderHelper
import com.example.pesatrack.workers.GoalReminderWorker
import com.example.pesatrack.workers.MonthlyAuditWorker
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import java.util.concurrent.TimeUnit

class PesaTrackApp : Application() {

    companion object {
        const val CHANNEL_BUDGET_ALERTS = "pesatrack_budget_alerts"
        const val CHANNEL_GOAL_REMINDERS = "pesatrack_goal_reminders"
        const val CHANNEL_TRANSACTION_DETECTED = "pesatrack_transaction_detected"
        lateinit var instance: PesaTrackApp
            private set
    }

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val userPreferences: UserPreferencesManager by lazy { UserPreferencesManager(this) }
    val voiceReader: VoiceReaderHelper by lazy { VoiceReaderHelper(this) }
    val repository: FinanceRepository by lazy {
        FinanceRepository(
            transactionDao = database.transactionDao(),
            categoryDao = database.categoryDao(),
            budgetPeriodDao = database.budgetPeriodDao(),
            financialGoalDao = database.financialGoalDao(),
            recurringExpenseDao = database.recurringExpenseDao(),
            detectedTransactionDao = database.detectedTransactionDao(),
            userPreferences = userPreferences
        )
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        setupAppCheck()
        AppLockManager.init()
        createNotificationChannels()
        setupGoalReminderWorker()
        MonthlyAuditWorker.schedule(this)
    }

    /**
     * App Check proves to Firebase that requests (e.g. PesaBot / Firebase AI Logic) come
     * from the genuine PesaTrack app, so nobody can copy the Firebase config and abuse it.
     * Debug builds use a debug token (printed in Logcat) that you register once in the
     * Firebase console; release builds use Google Play Integrity.
     */
    private fun setupAppCheck() {
        try {
            FirebaseApp.initializeApp(this)
            val factory = if (BuildConfig.DEBUG) {
                DebugAppCheckProviderFactory.getInstance()
            } else {
                PlayIntegrityAppCheckProviderFactory.getInstance()
            }
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory)
        } catch (e: Exception) {
            android.util.Log.e("PesaTrackApp", "App Check setup failed", e)
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val budgetChannel = NotificationChannel(
                CHANNEL_BUDGET_ALERTS,
                "Budget Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when approaching 80% or exceeding your set budget."
            }

            val goalChannel = NotificationChannel(
                CHANNEL_GOAL_REMINDERS,
                "Goal Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Reminders about your active purchase and financial goals."
            }

            val transactionChannel = NotificationChannel(
                CHANNEL_TRANSACTION_DETECTED,
                "Transaction Detection",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when transactions are detected from notifications or messaging apps."
            }

            notificationManager.createNotificationChannels(listOf(budgetChannel, goalChannel, transactionChannel))
        }
    }

    private fun setupGoalReminderWorker() {
        val workRequest = PeriodicWorkRequestBuilder<GoalReminderWorker>(
            24, TimeUnit.HOURS
        ).setConstraints(
            Constraints.Builder()
                .setRequiresBatteryNotLow(false)
                .build()
        ).build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "PesatrackGoalReminders",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }
}
