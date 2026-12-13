package com.example.pesatrack.services

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.pesatrack.PesaTrackApp
import com.example.pesatrack.data.local.entity.DetectedTransactionEntity
import com.example.pesatrack.data.local.entity.TransactionEntity
import com.example.pesatrack.util.BudgetNotificationHelper
import com.example.pesatrack.util.TransactionParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class TransactionNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val TAG = "PesaTrackNotifService"
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        // 1. Ignore notifications from our own app
        if (sbn.packageName == packageName) return

        val extras = sbn.notification.extras ?: return

        // 2. Extract notification details
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()

        // Choose the most descriptive text body (often bigText has the complete SMS or receipt)
        val content = when {
            !bigText.isNullOrBlank() -> bigText
            !text.isNullOrBlank() -> text
            !subText.isNullOrBlank() -> subText
            else -> return
        }

        // 3. Fast filter to check if message contains financial/transaction keywords
        if (!TransactionParser.isPotentialFinancialMessage(content, title, sbn.packageName)) {
            return
        }

        serviceScope.launch {
            try {
                val app = applicationContext as? PesaTrackApp ?: PesaTrackApp.instance
                val repo = app.repository
                val prefs = app.userPreferences

                // Check if user enabled the notification reader
                val isEnabled = prefs.notificationReaderEnabledFlow.first()
                if (!isEnabled) return@launch

                // Parse transaction
                val parsed = TransactionParser.parse(
                    rawMessage = content,
                    title = title,
                    packageName = sbn.packageName
                ) ?: return@launch

                // Deduplicate using referenceCode or a pseudo-reference based on content
                val refCode = TransactionParser.dedupKey(parsed)

                val alreadyExists = repo.existsDetectedByReference(refCode)
                if (alreadyExists) {
                    Log.d(TAG, "Transaction already detected: $refCode")
                    return@launch
                }

                val autoRecord = prefs.autoRecordTransactionsFlow.first()
                val activePeriod = repo.getActivePeriod().firstOrNull()

                if (autoRecord && activePeriod != null) {
                    // AUTO-RECORD MODE:
                    // 1. Resolve Category
                    val categories = repo.getAllCategories().first()
                    val matchedCategory = categories.firstOrNull {
                        it.name.equals(parsed.suggestedCategory, ignoreCase = true)
                    } ?: categories.firstOrNull {
                        if (parsed.type == "INCOME") it.type == "INCOME" else it.type == "EXPENSE"
                    } ?: categories.firstOrNull()

                    val categoryId = matchedCategory?.id ?: 1L

                    // 2. Insert into main transactions table
                    repo.insertTransaction(
                        TransactionEntity(
                            amount = repo.toHomeCurrency(parsed.amount, parsed.currency),
                            type = parsed.type,
                            categoryId = categoryId,
                            description = "${parsed.counterparty} (${parsed.senderName})",
                            date = parsed.timestamp,
                            periodId = activePeriod.id,
                            originalAmount = parsed.amount,
                            originalCurrency = parsed.currency
                        )
                    )

                    // 3. Save to detected_transactions with APPROVED status
                    repo.insertDetectedTransaction(
                        DetectedTransactionEntity(
                            referenceCode = refCode,
                            sender = parsed.senderName,
                            rawMessage = parsed.rawMessage,
                            amount = parsed.amount,
                            currency = parsed.currency,
                            type = parsed.type,
                            suggestedCategoryName = matchedCategory?.name ?: parsed.suggestedCategory,
                            counterparty = parsed.counterparty,
                            timestamp = parsed.timestamp,
                            status = DetectedTransactionEntity.STATUS_APPROVED
                        )
                    )

                    // 4. Notify user that it was automatically recorded
                    val currencySymbol = prefs.currencyCodeFlow.first()
                    BudgetNotificationHelper.sendTransactionDetectedAlert(
                        context = applicationContext,
                        title = "PesaTrack: Auto-Recorded $currencySymbol ${parsed.amount}",
                        message = "${parsed.type.lowercase().replaceFirstChar { it.uppercase() }}: ${parsed.counterparty} categorized under ${matchedCategory?.name ?: "General"}."
                    )

                } else {
                    // REVIEW MODE:
                    // Save to detected_transactions with PENDING status for user confirmation
                    repo.insertDetectedTransaction(
                        DetectedTransactionEntity(
                            referenceCode = refCode,
                            sender = parsed.senderName,
                            rawMessage = parsed.rawMessage,
                            amount = parsed.amount,
                            currency = parsed.currency,
                            type = parsed.type,
                            suggestedCategoryName = parsed.suggestedCategory,
                            counterparty = parsed.counterparty,
                            timestamp = parsed.timestamp,
                            status = DetectedTransactionEntity.STATUS_PENDING
                        )
                    )

                    // Notify user to review and confirm
                    BudgetNotificationHelper.sendTransactionDetectedAlert(
                        context = applicationContext,
                        title = "New Transaction Detected (${parsed.currency} ${parsed.amount})",
                        message = "${parsed.senderName}: ${parsed.counterparty} (${parsed.suggestedCategory}). Tap to review and confirm."
                    )
                }

            } catch (e: Exception) {
                Log.e(TAG, "Error processing transaction notification", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
