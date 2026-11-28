package com.example.pesatrack.util

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Service to dispatch real verification emails via REST APIs (Resend, SendGrid, etc.)
 */
object EmailService {

    private const val TAG = "EmailService"

    /**
     * Set your API key here (e.g. from https://resend.com or SendGrid).
     * For Resend, free accounts can send immediately to their verified email using "onboarding@resend.dev".
     */
    var resendApiKey: String = "" // Set via BuildConfig or user settings
    var sendGridApiKey: String = "" // e.g., "SG.xxxx"

    // Default sender for Resend sandbox / production
    var defaultSenderEmail: String = "PesaTrack Security <onboarding@resend.dev>"

    enum class EmailProvider {
        RESEND,
        SENDGRID
    }

    var activeProvider: EmailProvider = EmailProvider.RESEND

    /**
     * Asynchronously sends the 6-digit OTP code to the specified email address.
     */
    suspend fun sendOtpEmail(
        toEmail: String,
        otpCode: String,
        purpose: OtpPurpose
    ): Boolean = withContext(Dispatchers.IO) {
        val purposeText = when (purpose) {
            OtpPurpose.SIGN_UP_VERIFICATION -> "Account Verification"
            OtpPurpose.PASSWORD_RESET -> "Password Reset"
            OtpPurpose.PHONE_VERIFICATION -> "Verification"
        }

        val subject = "🔐 Your PesaTrack $purposeText Code: $otpCode"
        val htmlBody = buildHtmlEmailTemplate(otpCode, purposeText, toEmail)

        try {
            when (activeProvider) {
                EmailProvider.RESEND -> sendViaResend(toEmail, subject, htmlBody)
                EmailProvider.SENDGRID -> sendViaSendGrid(toEmail, subject, htmlBody)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send email to $toEmail: ${e.message}", e)
            false
        }
    }

    private fun sendViaResend(toEmail: String, subject: String, htmlBody: String): Boolean {
        if (resendApiKey.isBlank()) {
            Log.w(TAG, "Resend API key is blank. Email will not be dispatched to inbox, but local notification was posted.")
            return false
        }

        val url = URL("https://api.resend.com/emails")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Authorization", "Bearer $resendApiKey")
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        conn.doOutput = true
        conn.connectTimeout = 10000
        conn.readTimeout = 10000

        val payload = JSONObject().apply {
            put("from", defaultSenderEmail)
            put("to", JSONArray().put(toEmail))
            put("subject", subject)
            put("html", htmlBody)
        }

        OutputStreamWriter(conn.outputStream, "UTF-8").use { writer ->
            writer.write(payload.toString())
            writer.flush()
        }

        val responseCode = conn.responseCode
        val responseBody = if (responseCode in 200..299) {
            conn.inputStream.bufferedReader().use { it.readText() }
        } else {
            conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "Unknown error"
        }

        Log.d(TAG, "Resend Response [$responseCode]: $responseBody")
        conn.disconnect()

        return responseCode in 200..299
    }

    private fun sendViaSendGrid(toEmail: String, subject: String, htmlBody: String): Boolean {
        if (sendGridApiKey.isBlank()) {
            Log.w(TAG, "SendGrid API key is blank.")
            return false
        }

        val url = URL("https://api.sendgrid.com/v3/mail/send")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Authorization", "Bearer $sendGridApiKey")
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        conn.doOutput = true
        conn.connectTimeout = 10000
        conn.readTimeout = 10000

        val payload = JSONObject().apply {
            put("personalizations", JSONArray().put(
                JSONObject().put("to", JSONArray().put(JSONObject().put("email", toEmail)))
            ))
            put("from", JSONObject().put("email", "support@pesatrack.app").put("name", "PesaTrack Security"))
            put("subject", subject)
            put("content", JSONArray().put(
                JSONObject().put("type", "text/html").put("value", htmlBody)
            ))
        }

        OutputStreamWriter(conn.outputStream, "UTF-8").use { writer ->
            writer.write(payload.toString())
            writer.flush()
        }

        val responseCode = conn.responseCode
        conn.disconnect()

        return responseCode in 200..299
    }

    /**
     * Builds purpose-specific branded HTML email templates with PesaTrack logo and standard structure.
     */
    private fun buildHtmlEmailTemplate(otpCode: String, purposeText: String, recipientEmail: String): String {
        val isPasswordReset = purposeText.contains("Password", ignoreCase = true)

        val accentColor   = if (isPasswordReset) "#3B82F6" else "#10B981"
        val accentLight   = if (isPasswordReset) "#60A5FA" else "#34D399"
        val gradientStart = if (isPasswordReset) "#1E3A5F" else "#064E3B"
        val headerTitle   = if (isPasswordReset) "Password Reset Request" else "Verify Your Email Address"
        val iconEmoji     = if (isPasswordReset) "&#128274;" else "&#9989;" // 🔒 or ✅

        val bodyIntro = if (isPasswordReset)
            "We received a request to <strong>reset the password</strong> for your PesaTrack account linked to <strong>$recipientEmail</strong>. Use the code below to confirm it was you."
        else
            "Welcome to <strong>PesaTrack</strong>! To complete your sign-up and secure your account, please confirm your email address using the code below."

        val securityNote = if (isPasswordReset)
            "If you did <strong>not</strong> request a password reset, please ignore this email &mdash; your password will remain unchanged. Never share this code with anyone."
        else
            "If you did <strong>not</strong> create a PesaTrack account, you can safely ignore this email. PesaTrack staff will <strong>never</strong> ask for your verification code."

        return """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>PesaTrack &mdash; $headerTitle</title>
</head>
<body style="margin:0;padding:0;background-color:#0D1117;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;">

<table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0"
       style="background-color:#0D1117;padding:48px 16px;">
<tr><td align="center">

<!-- ═══════════ CARD ═══════════ -->
<table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0"
       style="max-width:520px;background-color:#161B22;border-radius:16px;border:1px solid #30363D;overflow:hidden;">

  <!-- ── HEADER / LOGO ── -->
  <tr>
    <td align="center"
        style="padding:36px 24px 28px;background:linear-gradient(160deg,$gradientStart 0%,#0D1117 100%);border-bottom:1px solid #30363D;">

      <!-- Hexagon logo mark (inline SVG — works in Gmail, Outlook, Apple Mail) -->
      <table role="presentation" cellspacing="0" cellpadding="0" border="0">
        <tr><td align="center" style="padding-bottom:12px;">
          <svg width="60" height="60" viewBox="0 0 60 60" xmlns="http://www.w3.org/2000/svg">
            <defs>
              <linearGradient id="g" x1="0%" y1="0%" x2="100%" y2="100%">
                <stop offset="0%" stop-color="$accentColor"/>
                <stop offset="100%" stop-color="$accentLight"/>
              </linearGradient>
            </defs>
            <polygon points="30,3 55,16.5 55,43.5 30,57 5,43.5 5,16.5"
                     fill="#0D1117" stroke="url(#g)" stroke-width="2.5"/>
            <text x="30" y="40" text-anchor="middle"
                  font-family="Arial,Helvetica,sans-serif" font-weight="800"
                  font-size="28" fill="$accentColor">P</text>
          </svg>
        </td></tr>
        <tr><td align="center">
          <span style="font-size:28px;font-weight:800;color:$accentColor;letter-spacing:-0.5px;">
            Pesa<span style="color:$accentLight;">Track</span>
          </span>
        </td></tr>
        <tr><td align="center" style="padding-top:5px;">
          <span style="font-size:11px;color:#8B949E;font-weight:500;letter-spacing:1px;text-transform:uppercase;">
            Secure &bull; Offline-First &bull; Personal Finance
          </span>
        </td></tr>
      </table>

    </td>
  </tr>

  <!-- ── PURPOSE BADGE ── -->
  <tr>
    <td align="center" style="padding:28px 32px 4px;">
      <div style="display:inline-block;padding:6px 18px;border-radius:20px;
                  background:#1C2128;border:1px solid $accentColor;
                  font-size:12px;font-weight:600;color:$accentLight;letter-spacing:0.5px;text-transform:uppercase;">
        $headerTitle
      </div>
    </td>
  </tr>

  <!-- ── ICON + INTRO TEXT ── -->
  <tr>
    <td style="padding:20px 32px 8px;text-align:center;">
      <div style="font-size:40px;margin-bottom:12px;">$iconEmoji</div>
      <p style="margin:0 0 18px;font-size:15px;line-height:1.7;color:#8B949E;">
        $bodyIntro
      </p>
    </td>
  </tr>

  <!-- ── OTP CODE BOX ── -->
  <tr>
    <td align="center" style="padding:4px 32px 20px;">
      <table role="presentation" cellspacing="0" cellpadding="0" border="0"
             style="background:#0D1117;border-radius:14px;border:2px dashed $accentColor;">
        <tr>
          <td style="padding:20px 36px;text-align:center;">
            <span style="display:block;font-family:'Courier New',Courier,monospace;
                         font-size:44px;font-weight:900;letter-spacing:12px;
                         color:$accentColor;line-height:1;">
              $otpCode
            </span>
            <span style="display:block;margin-top:10px;font-size:12px;color:#8B949E;">
              Valid for <strong style="color:$accentLight;">5 minutes only</strong>
            </span>
          </td>
        </tr>
      </table>
    </td>
  </tr>

  <!-- ── HOW TO USE ── -->
  <tr>
    <td style="padding:0 32px 24px;">
      <table role="presentation" cellspacing="0" cellpadding="0" border="0" width="100%"
             style="background:#1C2128;border-radius:10px;border-left:3px solid $accentColor;">
        <tr>
          <td style="padding:16px 18px;">
            <p style="margin:0 0 8px;font-size:13px;font-weight:700;color:#E6EDF3;">
              How to use this code:
            </p>
            <p style="margin:0;font-size:13px;line-height:1.75;color:#8B949E;">
              1. Open the <strong style="color:#E6EDF3;">PesaTrack</strong> app on your device.<br>
              2. Enter the 6-digit code in the verification field.<br>
              3. Tap <strong style="color:$accentLight;">Confirm</strong> to complete the process.
            </p>
          </td>
        </tr>
      </table>
    </td>
  </tr>

  <!-- ── SECURITY NOTICE ── -->
  <tr>
    <td style="padding:0 32px 28px;">
      <table role="presentation" cellspacing="0" cellpadding="0" border="0" width="100%"
             style="background:#161B22;border-radius:10px;border:1px solid #30363D;">
        <tr>
          <td style="padding:14px 16px;">
            <p style="margin:0;font-size:12px;line-height:1.65;color:#8B949E;">
              <strong style="color:#F0883E;">&#9888; Security Notice &mdash;</strong>
              $securityNote
            </p>
          </td>
        </tr>
      </table>
    </td>
  </tr>

  <!-- ── DIVIDER ── -->
  <tr><td style="padding:0 32px;"><div style="height:1px;background:#30363D;"></div></td></tr>

  <!-- ── FOOTER ── -->
  <tr>
    <td style="padding:22px 32px;text-align:center;">
      <p style="margin:0 0 6px;font-size:12px;color:#484F58;">
        This email was sent to <strong style="color:#8B949E;">$recipientEmail</strong>
        because a security action was initiated on your PesaTrack account.
      </p>
      <p style="margin:0 0 10px;font-size:12px;color:#484F58;">
        PesaTrack is an offline-first personal finance tracker.
        We will <strong>never</strong> ask for your password or full verification code via email.
      </p>
      <p style="margin:0;font-size:11px;color:#30363D;">
        &copy; 2026 PesaTrack &bull; Made with &#10084;&#65039; in Kenya &#127984;
      </p>
    </td>
  </tr>

</table>
<!-- /CARD -->

</td></tr>
</table>

</body>
</html>""".trimIndent()
    }
}
