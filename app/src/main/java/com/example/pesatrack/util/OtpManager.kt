package com.example.pesatrack.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.pesatrack.MainActivity
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class OtpPurpose {
    SIGN_UP_VERIFICATION,
    PASSWORD_RESET,
    PHONE_VERIFICATION
}

data class OtpEntry(
    val code: String,
    val target: String,
    val purpose: OtpPurpose,
    val expiresAtMillis: Long,
    val attempts: Int = 0
)

object OtpManager {

    private const val CHANNEL_ID = "pesatrack_otp_channel"
    private const val OTP_EXPIRY_MILLIS = 5 * 60 * 1000L // 5 minutes validity
    private const val MAX_OTP_ATTEMPTS = 5
    private val random = SecureRandom()

    // Store in-memory OTPs
    private val activeOtps = ConcurrentHashMap<String, OtpEntry>()

    /**
     * Generate a cryptographically secure 6-digit numeric OTP.
     */
    fun generateAndSendOtp(
        context: Context,
        target: String, // email or phone number
        purpose: OtpPurpose,
        isEmail: Boolean
    ): String {
        val code = String.format("%06d", random.nextInt(1_000_000))
        val key = buildKey(target, purpose)
        val expiresAt = System.currentTimeMillis() + OTP_EXPIRY_MILLIS

        activeOtps[key] = OtpEntry(
            code = code,
            target = target,
            purpose = purpose,
            expiresAtMillis = expiresAt
        )

        if (isEmail) {
            // The code must reach the user ONLY through their email inbox.
            // Showing it in a notification would let anyone holding the phone read it.
            CoroutineScope(Dispatchers.IO).launch {
                EmailService.sendOtpEmail(target, code, purpose)
            }
        } else {
            // No SMS gateway yet: fall back to a local notification for phone targets
            sendOtpNotification(context, target, code, purpose, isEmail)
        }

        return code
    }

    /**
     * Verify entered OTP code. After MAX_OTP_ATTEMPTS wrong guesses the code
     * is discarded and the user must request a new one.
     */
    fun verifyOtp(
        target: String,
        purpose: OtpPurpose,
        inputCode: String
    ): Boolean {
        val key = buildKey(target, purpose)
        val entry = activeOtps[key] ?: return false

        // Check expiry
        if (System.currentTimeMillis() > entry.expiresAtMillis) {
            activeOtps.remove(key)
            return false
        }

        val isValid = MessageDigest.isEqual(
            entry.code.toByteArray(),
            inputCode.trim().toByteArray()
        )

        if (isValid) {
            activeOtps.remove(key)
        } else {
            val updated = entry.copy(attempts = entry.attempts + 1)
            if (updated.attempts >= MAX_OTP_ATTEMPTS) {
                activeOtps.remove(key)
            } else {
                activeOtps[key] = updated
            }
        }
        return isValid
    }

    private fun buildKey(target: String, purpose: OtpPurpose): String {
        return "${target.lowercase().trim()}_${purpose.name}"
    }

    private fun sendOtpNotification(
        context: Context,
        target: String,
        code: String,
        purpose: OtpPurpose,
        isEmail: Boolean
    ) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Security & Verification Codes",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Verification OTPs for Account Registration and Password Recovery"
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val purposeText = when (purpose) {
            OtpPurpose.SIGN_UP_VERIFICATION -> "Account Verification"
            OtpPurpose.PASSWORD_RESET -> "Password Reset"
            OtpPurpose.PHONE_VERIFICATION -> "Mobile Phone Verification"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("PesaTrack $purposeText Code")
            .setContentText("Your verification OTP is: $code (Valid for 5 mins)")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Your PesaTrack $purposeText code for $target is:\n\n🔐 $code\n\nDo not share this OTP with anyone.")
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(777, notification)
    }
}