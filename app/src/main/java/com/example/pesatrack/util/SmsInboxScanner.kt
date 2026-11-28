package com.example.pesatrack.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SmsScanResult(
    val totalScanned: Int,
    val financialCount: Int,
    val transactions: List<ParsedTransaction>
)

object SmsInboxScanner {

    private const val TAG = "SmsInboxScanner"

    /**
     * Checks whether the user has granted READ_SMS permission.
     */
    fun hasPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Scans existing SMS messages from the local device inbox (e.g. M-PESA, Banks, MMFs),
     * extracts financial details, and returns structured ParsedTransaction items.
     */
    suspend fun scanInbox(context: Context, maxMessages: Int = 1000): SmsScanResult = withContext(Dispatchers.IO) {
        if (!hasPermission(context)) {
            Log.w(TAG, "Cannot scan SMS inbox: READ_SMS permission not granted.")
            return@withContext SmsScanResult(0, 0, emptyList())
        }

        val transactions = mutableListOf<ParsedTransaction>()
        var totalScanned = 0
        var financialCount = 0

        val inboxUri: Uri = Telephony.Sms.Inbox.CONTENT_URI
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )

        var cursor: Cursor? = null
        try {
            cursor = context.contentResolver.query(
                inboxUri,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )

            if (cursor != null && cursor.moveToFirst()) {
                val addressIndex = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIndex = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIndex = cursor.getColumnIndex(Telephony.Sms.DATE)

                do {
                    totalScanned++
                    val address = if (addressIndex != -1) cursor.getString(addressIndex) ?: "" else ""
                    val body = if (bodyIndex != -1) cursor.getString(bodyIndex) ?: "" else ""
                    val msgDate = if (dateIndex != -1) cursor.getLong(dateIndex) else System.currentTimeMillis()

                    if (body.isNotBlank() && TransactionParser.isPotentialFinancialMessage(body, address)) {
                        financialCount++
                        val parsed = TransactionParser.parse(
                            rawMessage = body,
                            title = address
                        )
                        if (parsed != null) {
                            // Use SMS delivery timestamp if parsed timestamp is just currentTimeMillis
                            val finalTimestamp = if (parsed.timestamp == System.currentTimeMillis() && msgDate > 0) {
                                msgDate
                            } else {
                                parsed.timestamp
                            }

                            transactions.add(parsed.copy(timestamp = finalTimestamp))
                        }
                    }

                    if (totalScanned >= maxMessages) break
                } while (cursor.moveToNext())
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error scanning SMS inbox: ${e.message}", e)
        } finally {
            cursor?.close()
        }

        Log.d(TAG, "Scanned $totalScanned SMS messages, identified $financialCount financial alerts, parsed ${transactions.size} transactions.")
        return@withContext SmsScanResult(
            totalScanned = totalScanned,
            financialCount = financialCount,
            transactions = transactions
        )
    }
}
