package com.example.pesatrack.util

import android.content.Context
import com.example.pesatrack.PesaTrackApp
import com.example.pesatrack.data.local.entity.DetectedTransactionEntity
import com.example.pesatrack.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The ONE place that turns SMS inbox messages into PesaTrack transactions.
 * Used by the Scan button, the automatic scan when the app opens,
 * and the notification listener when a new SMS arrives.
 */
object SmsAutoImporter {

    /** Only one import at a time, so two scans never fight over the same messages. */
    private val mutex = Mutex()

    data class ImportedItem(
        val parsed: ParsedTransaction,
        val recorded: Boolean,        // true = added to the budget, false = waiting in Pending Review
        val categoryName: String?
    )

    data class ImportResult(
        val scanned: Int,
        val imported: List<ImportedItem>
    )

    suspend fun importFromInbox(context: Context, maxMessages: Int = 1000): ImportResult = mutex.withLock {
        val app = context.applicationContext as PesaTrackApp
        val repo = app.repository
        val prefs = app.userPreferences

        val scan = SmsInboxScanner.scanInbox(app, maxMessages)
        val autoRecord = prefs.autoRecordTransactionsFlow.first()
        // Read categories straight from the database (a screen may not have loaded them yet)
        val categories = repo.getAllCategories().first()
        // Read your past choices once, before the loop (not once per message)
        val learned = repo.learnedCategories()
        val imported = mutableListOf<ImportedItem>()

        for (parsed in scan.transactions) {
            val refCode = TransactionParser.dedupKey(parsed)
            val txPeriod = repo.periodForDate(parsed.timestamp)
            val recordNow = autoRecord && txPeriod != null
            // 1st choice: what you picked before for this name. Then the parser's guess.
            val learnedId = learned[repo.learnKey(parsed.type, parsed.counterparty)]
            val category = categories.firstOrNull { it.id == learnedId }
            ?: categories.firstOrNull {
                it.name.equals(parsed.suggestedCategory, ignoreCase = true)
            } ?: categories.firstOrNull {
                if (parsed.type == "INCOME") it.type == "INCOME" else it.type == "EXPENSE"
            }

            // Claim the reference FIRST: -1 means this message is already saved
            val claimed = repo.insertDetectedTransaction(
                DetectedTransactionEntity(
                    referenceCode = refCode,
                    sender = parsed.senderName,
                    rawMessage = parsed.rawMessage,
                    amount = parsed.amount,
                    currency = parsed.currency,
                    type = parsed.type,
                    suggestedCategoryName = category?.name ?: parsed.suggestedCategory,
                    counterparty = parsed.counterparty,
                    timestamp = parsed.timestamp,
                    status = if (recordNow) DetectedTransactionEntity.STATUS_APPROVED
                             else DetectedTransactionEntity.STATUS_PENDING
                )
            ) != -1L
            if (!claimed) continue

            if (recordNow && txPeriod != null) {
                repo.insertTransaction(
                    TransactionEntity(
                        amount = repo.toHomeCurrency(parsed.amount, parsed.currency),
                        type = parsed.type,
                        categoryId = category?.id ?: 1L,
                        description = "${parsed.counterparty} (${parsed.senderName})",
                        date = parsed.timestamp,
                        periodId = txPeriod.id,
                        originalAmount = parsed.amount,
                        originalCurrency = parsed.currency
                    )
                )
            }
            imported.add(ImportedItem(parsed, recordNow, category?.name))
        }

        ImportResult(scan.totalScanned, imported)
    }
}