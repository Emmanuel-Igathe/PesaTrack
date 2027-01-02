package com.example.pesatrack.services

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.pesatrack.PesaTrackApp
import com.example.pesatrack.data.local.entity.DetectedTransactionEntity
import com.example.pesatrack.data.local.entity.TransactionEntity
import com.example.pesatrack.util.BudgetNotificationHelper
import com.example.pesatrack.util.SmsAutoImporter
import com.example.pesatrack.util.SmsInboxScanner
import com.example.pesatrack.util.TransactionParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class TransactionNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val TAG = "PesaTrackNotifService"
        /** Give the SMS app a moment to save the message into the inbox before we read it. */
        private const val SMS_SAVE_DELAY_MS = 2_000L
        /** Only alert for messages from the last 10 minutes, never for old ones found on the way. */
        private const val RECENT_WINDOW_MS = 10 * 60 * 1000L
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        // 1. Ignore notifications from our own app
        if (sbn.packageName == packageName) return

        // 2. Ignore group summaries ("3 new messages"): each real message arrives on its own as well
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        // 3. SMS app (Truecaller, Samsung Messages...): its notification text is often shortened or
        //    reformatted, so use it only as a signal and read the REAL SMS from the inbox instead.
        if (TransactionParser.isSmsApp(sbn.packageName) && SmsInboxScanner.hasPermission(applicationContext)) {
            importLatestSms()
            return
        }

        val extras = sbn.notification.extras ?: return

        // 4. Extract notification details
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

        // 5. Trusted source (bank/M-PESA app, or SMS/email from a financial sender) + money keywords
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

                // Same key as the SMS import, so a message seen by both is only saved once
                val refCode = TransactionParser.dedupKey(parsed)

                val autoRecord = prefs.autoRecordTransactionsFlow.first()
                val activePeriod = repo.getActivePeriod().firstOrNull()

                if (autoRecord && activePeriod != null) {
                    // AUTO-RECORD MODE
                    // 1. Resolve Category
                    val categories = repo.getAllCategories().first()
                    val learnedId = repo.learnedCategories()[repo.learnKey(parsed.type, parsed.counterparty)]
                    val matchedCategory = categories.firstOrNull { it.id == learnedId }
                        ?: categories.firstOrNull {
                            it.name.equals(parsed.suggestedCategory, ignoreCase = true)
                        } ?: categories.firstOrNull {
                            if (parsed.type == "INCOME") it.type == "INCOME" else it.type == "EXPENSE"
                        } ?: categories.firstOrNull()


                    val categoryId = matchedCategory?.id ?: 1L

                    // 2. Claim the reference FIRST. The database accepts each referenceCode only once
                    //    (unique index), so -1 means another copy of this message already got here.
                    val claimed = repo.insertDetectedTransaction(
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
                    ) != -1L
                    if (!claimed) {
                        Log.d(TAG, "Duplicate ignored: $refCode")
                        return@launch
                    }

                    // 3. Only the copy that won the claim records the transaction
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

                    // 4. Notify user that it was automatically recorded
                    BudgetNotificationHelper.sendTransactionDetectedAlert(
                        context = applicationContext,
                        title = "PesaTrack: Auto-Recorded ${parsed.currency} ${parsed.amount}",
                        message = "${parsed.type.lowercase().replaceFirstChar { it.uppercase() }}: ${parsed.counterparty} categorized under ${matchedCategory?.name ?: "General"}."
                    )

                } else {
                    // REVIEW MODE: save as PENDING for the user to confirm.
                    // Same claim rule: -1 means it is already saved, so no second alert.
                    val claimed = repo.insertDetectedTransaction(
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
                    ) != -1L
                    if (!claimed) {
                        Log.d(TAG, "Duplicate ignored: $refCode")
                        return@launch
                    }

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

    /** A new SMS arrived: read the newest inbox messages and import any new transactions. */
    private fun importLatestSms() {
        serviceScope.launch {
            try {
                val prefs = PesaTrackApp.instance.userPreferences
                if (!prefs.notificationReaderEnabledFlow.first()) return@launch

                delay(SMS_SAVE_DELAY_MS)
                val result = SmsAutoImporter.importFromInbox(applicationContext, maxMessages = 30)
                Log.d(TAG, "SMS arrived: imported ${result.imported.size} new transaction(s)")

                val now = System.currentTimeMillis()
                for (item in result.imported) {
                    if (now - item.parsed.timestamp > RECENT_WINDOW_MS) continue
                    val p = item.parsed
                    if (item.recorded) {
                        BudgetNotificationHelper.sendTransactionDetectedAlert(
                            context = applicationContext,
                            title = "PesaTrack: Auto-Recorded ${p.currency} ${p.amount}",
                            message = "${p.type.lowercase().replaceFirstChar { it.uppercase() }}: ${p.counterparty} categorized under ${item.categoryName ?: "General"}."
                        )
                    } else {
                        BudgetNotificationHelper.sendTransactionDetectedAlert(
                            context = applicationContext,
                            title = "New Transaction Detected (${p.currency} ${p.amount})",
                            message = "${p.senderName}: ${p.counterparty} (${p.suggestedCategory}). Tap to review and confirm."
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error importing SMS from inbox", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}