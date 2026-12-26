package com.example.pesatrack.util

import java.text.SimpleDateFormat
import java.util.*
import java.util.regex.Pattern

data class ParsedTransaction(
    val referenceCode: String?,
    val senderName: String,
    val rawMessage: String,
    val amount: Double,
    val currency: String = "KES",
    val type: String, // "EXPENSE", "INCOME", "SAVINGS"
    val counterparty: String,
    val suggestedCategory: String,
    val timestamp: Long = System.currentTimeMillis()
)

object TransactionParser {

    private const val MP_HEAD = """([A-Z0-9]{8,12})\s+Confirmed\.?\s*"""
    private const val MP_AMT = """(?:Ksh|KES)\s*([0-9,]+(?:\.[0-9]{1,2})?)"""
    private const val MP_WHEN = """\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4})\s+at\s+(\d{1,2}:\d{2}\s*[AaPp][Mm])"""
    private const val MP_NAME = """([A-Za-z][A-Za-z0-9 &'.\-]*?)"""
    private const val MP_ID = """(?:\s+\+?[0-9][0-9*]{4,13})?"""   // full, masked or business number

        // ---------- Who may give us transactions (fix tracker step 5) ----------

    /** Chat and social apps: people type "send me Ksh 500" here. Never real receipts. */
    private val BLOCKED_APP_PACKAGES = listOf(
        "com.whatsapp", "org.telegram", "org.thunderdog.challegram", "com.facebook",
        "com.instagram", "com.snapchat", "com.twitter", "com.zhiliaoapp", "com.ss.android",
        "com.discord", "com.viber", "com.skype", "com.google.android.apps.dynamite", "com.slack"
    )

    /** Bank, mobile-money, MMF and payment apps: their own notifications are trusted. */
    private val FINANCIAL_APP_KEYWORDS = listOf(
        "mpesa", "safaricom", "airtel", "equity", "kcb", "ncba", "coop", "stanbic", "absa",
        "imbank", "dtb", "familybank", "sidian", "standardchartered", "paypal", "payoneer",
        "transferwise", "remitly", "worldremit", "sanlam", "britam", "cytonn", "etica", "oldmutual"
    )

    /** SMS and email apps: trusted only when the SENDER is a known financial sender. */
    private val SMS_OR_EMAIL_APP_KEYWORDS = listOf(
        "messaging", "mms", "sms", "truecaller", "android.gm", "mail", "outlook"
    )

    /**
     * Financial sender names, as they appear in an SMS sender ID, email sender or notification title.
     * Words of 4 letters or fewer must match a whole word ("CIC" yes, "Cicily" no).
     */
    private val TRUSTED_SENDER_KEYWORDS = listOf(
        "mpesa", "fuliza", "mshwari", "airtel", "equity", "kcb", "ncba", "ncbabank", "loop",
        "coop", "coopbank", "stanbic", "absa", "imbank", "dtb", "familybank", "sidian",
        "nationalbank", "stanchart", "standardchartered", "sanlam", "cic", "britam", "etica",
        "cytonn", "oldmutual", "stanlib", "paypal", "payoneer", "wise", "remitly", "worldremit"
    )

    /** Business short codes such as 40404. Private people do not have them. */
    private val SHORT_CODE = Regex("""\d{3,6}""")

    /**
     * Decides whether a message is worth trying to read as a transaction.
     *
     * 1. Is the SOURCE trusted? See [isTrustedSource].
     * 2. Does the text talk about money? (keyword check)
     */
    fun isPotentialFinancialMessage(text: String, title: String? = null, packageName: String? = null): Boolean {
        if (!isTrustedSource(title, packageName)) return false

        val combined = "$title $text".lowercase(Locale.ROOT)
        val knownKeywords = listOf(
            "confirmed", "ksh", "kes", "debited", "credited", "sent to", "paid to",
            "received from", "trans id", "airtime", "debit alert", "credit alert",
            "m-pesa", "mpesa", "airtel money", "equity", "kcb", "co-op", "coop bank",
            "ncba", "loop", "stanbic", "absa", "account", "balance is",
            "mmf", "money market", "fund", "sanlam", "cic", "britam", "kuza", "etica",
            "stanlib", "cytonn", "old mutual", "interest", "units", "yield", "dividend",
            "paypal", "payoneer", "pioneer", "wise", "remitly", "worldremit", "upwork", "fiverr"
        )
        return knownKeywords.any { combined.contains(it) }
    }

    /**
     * May this app / sender give us transactions?
     * - SMS inbox scan (no packageName): any business sender ID, never a personal phone number
     * - WhatsApp, Telegram and other chat apps: never
     * - Bank / M-PESA / payment apps: always
     * - SMS and email apps: only when the sender is a known financial sender
     * - Every other app: never
     */
    fun isTrustedSource(title: String?, packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) {
            // SMS inbox scan: title is the raw sender address, e.g. "MPESA", "40404" or "+254712345678"
            val sender = title?.trim().orEmpty()
            if (sender.isEmpty()) return false
            return isTrustedSender(sender) || !looksLikePhoneNumber(sender)
        }

        val pkg = packageName.lowercase(Locale.ROOT)
        return when {
            BLOCKED_APP_PACKAGES.any { pkg.startsWith(it) } -> false
            FINANCIAL_APP_KEYWORDS.any { pkg.contains(it) } -> true
            SMS_OR_EMAIL_APP_KEYWORDS.any { pkg.contains(it) } -> isTrustedSender(title)
            else -> false
        }
    }

    /** Default SMS apps (Samsung Messages, Google Messages, Truecaller...). Their real text is in the SMS inbox. */
    fun isSmsApp(packageName: String?): Boolean {
        val pkg = packageName?.lowercase(Locale.ROOT) ?: return false
        return listOf("messaging", "mms", "sms", "truecaller").any { pkg.contains(it) }
    }

    /** Is this sender a bank, mobile-money, MMF or payment company (or a business short code)? */
    private fun isTrustedSender(sender: String?): Boolean {
        if (sender.isNullOrBlank()) return false
        val trimmed = sender.trim()
        if (SHORT_CODE.matches(trimmed)) return true

        // "Co-op Bank" -> words [co, op, bank], joined "coopbank"
        val words = trimmed.lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotEmpty() }
        val joined = words.joinToString("")

        return TRUSTED_SENDER_KEYWORDS.any { key ->
            if (key.length <= 4) words.any { it == key || it == key + "bank" }
            else joined.contains(key)
        }
    }

    /** "+254 712 345 678" or "0712345678": a private person, never a genuine M-PESA or bank receipt. */
    private fun looksLikePhoneNumber(sender: String): Boolean {
        val digits = sender.replace(Regex("""[\s\-()+]"""), "")
        return digits.length >= 7 && digits.all { it.isDigit() }
    }

    /**
     * Parses a raw text message from a notification into a structured ParsedTransaction.
     * Returns null if no transaction pattern matches.
     */
    fun parse(rawMessage: String, title: String? = null, packageName: String? = null): ParsedTransaction? {
        val cleanMessage = rawMessage.replace("\n", " ").trim()
        val combined = if (!title.isNullOrBlank()) "$title - $cleanMessage" else cleanMessage

        // Determine sender label
        val senderLabel = detectSenderLabel(title, packageName, cleanMessage)

        // 1. Check Safaricom M-PESA
        parseMpesa(cleanMessage, senderLabel)?.let { return it }

        // 2. Check Airtel Money
        parseAirtelMoney(cleanMessage, senderLabel)?.let { return it }

        // 3. Check Money Market Funds (MMFs)
        parseMmfAlert(cleanMessage, senderLabel)?.let { return it }

        // 4. Check PayPal, Payoneer / Pioneer & Digital Wallets
        parseDigitalWallets(cleanMessage, senderLabel)?.let { return it }

        // 5. Check Bank alerts (Equity, KCB, Co-op, NCBA, etc.)
        parseBankAlert(cleanMessage, senderLabel)?.let { return it }

        // 6. Check Generic Financial patterns
        parseGeneric(cleanMessage, senderLabel)?.let { return it }

        return null
    }

    // -------------------------------------------------------------
    // SAFARICOM M-PESA PARSER
    // -------------------------------------------------------------
    private fun parseMpesa(text: String, senderLabel: String): ParsedTransaction? {
        // Pattern 3 (checked first): MPESA Paybill
        // e.g. "QA12BC34DG Confirmed. Ksh1,200.00 paid to KPLC PREPAID for account 12345678901 on 15/10/26 at 1:45 PM."
        val paybillPattern = Pattern.compile(
            MP_HEAD + MP_AMT + """\s+(?:sent|paid)\s+to\s+""" + MP_NAME + """\.?\s+for\s+account\s+(\S+?)""" + MP_WHEN,
            Pattern.CASE_INSENSITIVE
        )
        var matcher = paybillPattern.matcher(text)
        if (matcher.find()) {
            val ref = matcher.group(1)
            val amount = parseAmount(matcher.group(2))
            val merchant = cleanCounterparty(matcher.group(3))
            val account = matcher.group(4)
            val counterparty = "$merchant ($account)"
            val timestamp = parseDateTime(matcher.group(5), matcher.group(6))
            val category = classifyCategory(merchant, text, isIncome = false)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { "M-PESA" },
                rawMessage = text,
                amount = amount,
                currency = "KES",
                type = "EXPENSE",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = timestamp
            )
        }

        // Pattern 1: MPESA Send Money
        // e.g. "QA12BC34DE Confirmed. Ksh500.00 sent to JOHN DOE 0712345678 on 15/10/26 at 11:30 AM."
        val sendMoneyPattern = Pattern.compile(
            MP_HEAD + MP_AMT + """\s+sent\s+to\s+""" + MP_NAME + MP_ID + """\.?""" + MP_WHEN,
            Pattern.CASE_INSENSITIVE
        )
        matcher = sendMoneyPattern.matcher(text)
        if (matcher.find()) {
            val ref = matcher.group(1)
            val amount = parseAmount(matcher.group(2))
            val counterparty = cleanCounterparty(matcher.group(3))
            val timestamp = parseDateTime(matcher.group(4), matcher.group(5))
            val category = classifyCategory(counterparty, text, isIncome = false)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { "M-PESA" },
                rawMessage = text,
                amount = amount,
                currency = "KES",
                type = "EXPENSE",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = timestamp
            )
        }

        // Pattern 2: MPESA Buy Goods (Till)
        // e.g. "QA12BC34DF Confirmed. Ksh850.00 paid to NAIVAS SUPERMARKET. on 15/10/26 at 4:20 PM."
        val buyGoodsPattern = Pattern.compile(
            "([A-Z0-9]{8,12})\\s+Confirmed\\.\\s*(?:Ksh|KES)\\s*([0-9,]+\\.?[0-9]*)\\s+paid to\\s+([A-Za-z0-9\\s&'\\-\\.]+?)\\.\\s+on\\s+(\\d{1,2}/\\d{1,2}/\\d{2,4})\\s+at\\s+(\\d{1,2}:\\d{2}\\s*(?:AM|PM|am|pm))",
            Pattern.CASE_INSENSITIVE
        )
        matcher = buyGoodsPattern.matcher(text)
        if (matcher.find()) {
            val ref = matcher.group(1)
            val amount = parseAmount(matcher.group(2))
            val counterparty = cleanCounterparty(matcher.group(3))
            val timestamp = parseDateTime(matcher.group(4), matcher.group(5))
            val category = classifyCategory(counterparty, text, isIncome = false)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { "M-PESA" },
                rawMessage = text,
                amount = amount,
                currency = "KES",
                type = "EXPENSE",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = timestamp
            )
        }

        // Pattern 4: MPESA Received Money
        // e.g. "QA12BC34DH Confirmed. You have received Ksh3,500.00 from JANE DOE 0798765432 on 15/10/26 at 9:15 AM."
        val receivedPattern = Pattern.compile(
            MP_HEAD + """You\s+have\s+received\s+""" + MP_AMT + """\s+from\s+""" + MP_NAME + MP_ID + """\.?""" + MP_WHEN,
            Pattern.CASE_INSENSITIVE
        )
        matcher = receivedPattern.matcher(text)
        if (matcher.find()) {
            val ref = matcher.group(1)
            val amount = parseAmount(matcher.group(2))
            val counterparty = cleanCounterparty(matcher.group(3))
            val timestamp = parseDateTime(matcher.group(4), matcher.group(5))
            val category = classifyCategory(counterparty, text, isIncome = true)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { "M-PESA" },
                rawMessage = text,
                amount = amount,
                currency = "KES",
                type = "INCOME",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = timestamp
            )
        }

        // Pattern 5: MPESA Airtime
        // e.g. "QA12BC34DI Confirmed. You bought Ksh100.00 of airtime for 0712345678 on 15/10/26 at 8:00 AM."
        val airtimePattern = Pattern.compile(
            "([A-Z0-9]{8,12})\\s+Confirmed\\.\\s*You bought\\s*(?:Ksh|KES)\\s*([0-9,]+\\.?[0-9]*)\\s+of airtime(?:\\s+for\\s+([^\\s]+))?",
            Pattern.CASE_INSENSITIVE
        )
        matcher = airtimePattern.matcher(text)
        if (matcher.find()) {
            val ref = matcher.group(1)
            val amount = parseAmount(matcher.group(2))
            val recipient = matcher.group(3) ?: "My Phone"
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { "M-PESA" },
                rawMessage = text,
                amount = amount,
                currency = "KES",
                type = "EXPENSE",
                counterparty = "Airtime ($recipient)",
                suggestedCategory = "Airtime & Data",
                timestamp = System.currentTimeMillis()
            )
        }

        // Pattern 6: MPESA Cash Withdrawal
        // e.g. "QA12BC34DJ Confirmed. Ksh2,000.00 withdrawn from 123456 - AGENT NAME on 15/10/26 at 10:00 AM."
        val withdrawPattern = Pattern.compile(
            "([A-Z0-9]{8,12})\\s+Confirmed\\.\\s*(?:Ksh|KES)\\s*([0-9,]+\\.?[0-9]*)\\s+withdrawn from\\s+([A-Za-z0-9\\s&'\\-\\.]+?)\\s+on\\s+(\\d{1,2}/\\d{1,2}/\\d{2,4})\\s+at\\s+(\\d{1,2}:\\d{2}\\s*(?:AM|PM|am|pm))",
            Pattern.CASE_INSENSITIVE
        )
        matcher = withdrawPattern.matcher(text)
        if (matcher.find()) {
            val ref = matcher.group(1)
            val amount = parseAmount(matcher.group(2))
            val agent = cleanCounterparty(matcher.group(3))
            val timestamp = parseDateTime(matcher.group(4), matcher.group(5))
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { "M-PESA" },
                rawMessage = text,
                amount = amount,
                currency = "KES",
                type = "EXPENSE",
                counterparty = "Withdrawal: $agent",
                suggestedCategory = "Other Expenses",
                timestamp = timestamp
            )
        }

        // Pattern 7: M-Shwari / Lock Savings transfer
        // e.g. "QA12BC34DK Confirmed. Ksh500.00 transferred to M-Shwari lock savings account on 15/10/26."
        val savingsPattern = Pattern.compile(
            "([A-Z0-9]{8,12})\\s+Confirmed\\.\\s*(?:Ksh|KES)\\s*([0-9,]+\\.?[0-9]*)\\s+transferred to\\s+(M-Shwari|Lock Savings|KCB M-PESA)",
            Pattern.CASE_INSENSITIVE
        )
        matcher = savingsPattern.matcher(text)
        if (matcher.find()) {
            val ref = matcher.group(1)
            val amount = parseAmount(matcher.group(2))
            val target = matcher.group(3)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { "M-PESA" },
                rawMessage = text,
                amount = amount,
                currency = "KES",
                type = "SAVINGS",
                counterparty = target,
                suggestedCategory = "Savings",
                timestamp = System.currentTimeMillis()
            )
        }

        return null
    }

    // -------------------------------------------------------------
    // AIRTEL MONEY PARSER
    // -------------------------------------------------------------
    private fun parseAirtelMoney(text: String, senderLabel: String): ParsedTransaction? {
        if (!text.contains("airtel", ignoreCase = true)) return null

        val ref = extractReference(text)

        // Airtel Sent: "You have sent Ksh750 to PETER KAMAU on 15/10/26."
        val airtelSendPattern = Pattern.compile(
            "(?:sent|paid)\\s*(?:Ksh|KES|UGX|TZS)?\\s*([0-9,]+\\.?[0-9]*)\\s+to\\s+([A-Za-z0-9\\s'\\-\\.]+?)(?:\\s+on\\s+.*|\\.|$)",
            Pattern.CASE_INSENSITIVE
        )
        var matcher = airtelSendPattern.matcher(text)
        if (matcher.find()) {
            val amount = parseAmount(matcher.group(1))
            val counterparty = cleanCounterparty(matcher.group(2))
            val category = classifyCategory(counterparty, text, isIncome = false)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { "Airtel Money" },
                rawMessage = text,
                amount = amount,
                currency = "KES",
                type = "EXPENSE",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = System.currentTimeMillis()
            )
        }

        // Airtel Received: "You have received Ksh1,500 from JANE on 15/10/26."
        val airtelRecvPattern = Pattern.compile(
            "received\\s*(?:Ksh|KES|UGX|TZS)?\\s*([0-9,]+\\.?[0-9]*)\\s+from\\s+([A-Za-z0-9\\s'\\-\\.]+?)(?:\\s+on\\s+.*|\\.|$)",
            Pattern.CASE_INSENSITIVE
        )
        matcher = airtelRecvPattern.matcher(text)
        if (matcher.find()) {
            val amount = parseAmount(matcher.group(1))
            val counterparty = cleanCounterparty(matcher.group(2))
            val category = classifyCategory(counterparty, text, isIncome = true)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { "Airtel Money" },
                rawMessage = text,
                amount = amount,
                currency = "KES",
                type = "INCOME",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = System.currentTimeMillis()
            )
        }

        return null
    }

    // -------------------------------------------------------------
    // MONEY MARKET FUNDS (MMFs) & UNIT TRUSTS PARSER
    // -------------------------------------------------------------
    private fun parseMmfAlert(text: String, senderLabel: String): ParsedTransaction? {
        val lower = text.lowercase(Locale.ROOT)
        val isMmfContext = lower.contains("mmf") || lower.contains("money market") ||
                lower.contains("unit trust") || lower.contains("sanlam") || lower.contains("cic") ||
                lower.contains("britam") || lower.contains("kuza") || lower.contains("etica") ||
                lower.contains("stanlib") || lower.contains("cytonn") || lower.contains("old mutual")

        if (!isMmfContext) return null

        val ref = extractReference(text)
        val mmfName = when {
            lower.contains("sanlam") -> "Sanlam MMF"
            lower.contains("cic") -> "CIC MMF"
            lower.contains("britam") -> "Britam MMF"
            lower.contains("kuza") -> "Kuza MMF"
            lower.contains("etica") -> "Etica MMF"
            lower.contains("stanlib") -> "Stanlib MMF"
            lower.contains("cytonn") -> "Cytonn MMF"
            lower.contains("old mutual") -> "Old Mutual MMF"
            lower.contains("co-op") || lower.contains("coop") -> "Co-op MMF"
            lower.contains("ncba") -> "NCBA MMF"
            else -> "Money Market Fund"
        }

        // Pattern 1: Interest earned/distribution (Income)
        // e.g. "Dear Customer, daily interest of KES 42.50 has been credited to your MMF account 12345."
        val interestPattern = Pattern.compile(
            "(?:daily\\s+)?interest\\s+(?:of\\s+)?(?:KES|Ksh)?\\s*([0-9,]+\\.?[0-9]*)",
            Pattern.CASE_INSENSITIVE
        )
        var m = interestPattern.matcher(text)
        if (m.find()) {
            val amount = parseAmount(m.group(1))
            if (amount > 0) {
                return ParsedTransaction(
                    referenceCode = ref,
                    senderName = senderLabel.ifBlank { mmfName },
                    rawMessage = text,
                    amount = amount,
                    currency = "KES",
                    type = "INCOME",
                    counterparty = "$mmfName (Interest)",
                    suggestedCategory = "Investments",
                    timestamp = System.currentTimeMillis()
                )
            }
        }

        // Pattern 2: Withdrawal processed / redeemed to M-PESA or Bank (Income to user's wallet)
        // e.g. "Your withdrawal of KES 10,000 from Kuza Money Market Fund has been processed to your M-PESA."
        val withdrawalPattern = Pattern.compile(
            "(?:(?:withdrawal|redemption)\\s+(?:of\\s+)?(?:KES|Ksh)?\\s*([0-9,]+\\.?[0-9]*)|(?:KES|Ksh)\\s*([0-9,]+\\.?[0-9]*)\\s+(?:withdrawn|redeemed))",
            Pattern.CASE_INSENSITIVE
        )
        m = withdrawalPattern.matcher(text)
        if (m.find()) {
            val amountStr = m.group(1) ?: m.group(2) ?: "0"
            val amount = parseAmount(amountStr)
            if (amount > 0) {
                return ParsedTransaction(
                    referenceCode = ref,
                    senderName = senderLabel.ifBlank { mmfName },
                    rawMessage = text,
                    amount = amount,
                    currency = "KES",
                    type = "INCOME",
                    counterparty = "$mmfName (Withdrawal)",
                    suggestedCategory = "Investments",
                    timestamp = System.currentTimeMillis()
                )
            }
        }

        // Pattern 3: Deposit / Top-up / Investment (Savings / Investment Outflow)
        // e.g. "Confirmed. Ksh 5,000.00 received into your CIC Money Market Fund account 12345."
        // e.g. "Your investment of KES 10,000 into Sanlam Money Market Fund has been processed."
        val depositPattern = Pattern.compile(
            "(?:(?:received|investment|deposit|top[\\s\\-]?up)\\s+(?:of\\s+)?(?:KES|Ksh)?\\s*([0-9,]+\\.?[0-9]*)|(?:KES|Ksh)\\s*([0-9,]+\\.?[0-9]*)\\s+(?:received|deposited))",
            Pattern.CASE_INSENSITIVE
        )
        m = depositPattern.matcher(text)
        if (m.find()) {
            val amountStr = m.group(1) ?: m.group(2) ?: "0"
            val amount = parseAmount(amountStr)
            if (amount > 0) {
                return ParsedTransaction(
                    referenceCode = ref,
                    senderName = senderLabel.ifBlank { mmfName },
                    rawMessage = text,
                    amount = amount,
                    currency = "KES",
                    type = "SAVINGS",
                    counterparty = mmfName,
                    suggestedCategory = "Savings",
                    timestamp = System.currentTimeMillis()
                )
            }
        }

        return null
    }

    // -------------------------------------------------------------
    // PAYPAL, PAYONEER / PIONEER & DIGITAL WALLETS PARSER
    // -------------------------------------------------------------
    private fun parseDigitalWallets(text: String, senderLabel: String): ParsedTransaction? {
        val lower = text.lowercase(Locale.ROOT)
        val isPaypal = lower.contains("paypal")
        val isPayoneer = lower.contains("payoneer") || lower.contains("pioneer")
        val isWise = lower.contains("wise") || lower.contains("transferwise")
        val isRemit = lower.contains("remitly") || lower.contains("worldremit")

        if (!isPaypal && !isPayoneer && !isWise && !isRemit) return null

        val wallet = when {
            isPaypal -> "PayPal"
            isPayoneer -> "Payoneer"
            isWise -> "Wise"
            isRemit -> "Remittance"
            else -> "Digital Wallet"
        }

        val currency = detectCurrency(text)
        val ref = extractReference(text)

        // Pattern 1: Payment received (e.g. from Upwork, Fiverr, Client)
        // e.g. "Payment of 500.00 USD from Upwork Escrow Inc. has been received into your account."
        val recvPattern1 = Pattern.compile(
            "payment\\s+of\\s+(?:USD|EUR|GBP|KES|CAD|AUD|\\$|€|£)?\\s*([0-9,]+\\.?[0-9]*)\\s*(?:USD|EUR|GBP|KES|CAD|AUD)?\\s+from\\s+(.+?)\\s+has been received",
            Pattern.CASE_INSENSITIVE
        )
        var m = recvPattern1.matcher(text)
        if (m.find()) {
            val amount = parseAmount(m.group(1))
            val counterparty = cleanCounterparty(m.group(2))
            val category = classifyCategory(counterparty, text, isIncome = true)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { wallet },
                rawMessage = text,
                amount = amount,
                currency = currency,
                type = "INCOME",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = System.currentTimeMillis()
            )
        }

        // Pattern 2: You received ... from ...
        // e.g. "PayPal: You received $150.00 USD from John Doe. Ref: 1AB23456CD"
        val recvPattern2 = Pattern.compile(
            "(?:received|credited\\s+with)\\s+(?:a\\s+payment\\s+of\\s+)?(?:USD|EUR|GBP|KES|CAD|AUD|\\$|€|£)?\\s*([0-9,]+\\.?[0-9]*)\\s*(?:USD|EUR|GBP|KES|CAD|AUD)?\\s*(?:from\\s+([^,\\n\\(\\)]+?)(?:\\.|\\s+Ref|$))?",
            Pattern.CASE_INSENSITIVE
        )
        m = recvPattern2.matcher(text)
        if (m.find()) {
            val amount = parseAmount(m.group(1))
            val counterparty = cleanCounterparty(m.group(2) ?: "$wallet Transfer")
            val category = classifyCategory(counterparty, text, isIncome = true)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { wallet },
                rawMessage = text,
                amount = amount,
                currency = currency,
                type = "INCOME",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = System.currentTimeMillis()
            )
        }

        // Pattern 3: X sent you ...
        // e.g. "PayPal: Jane Smith sent you $50.00 USD."
        val recvPattern3 = Pattern.compile(
            "([A-Za-z0-9\\s'\\-\\.]+?)\\s+sent\\s+you\\s+(?:USD|EUR|GBP|KES|CAD|AUD|\\$|€|£)?\\s*([0-9,]+\\.?[0-9]*)",
            Pattern.CASE_INSENSITIVE
        )
        m = recvPattern3.matcher(text)
        if (m.find()) {
            val sender = cleanCounterparty(m.group(1).replace("PayPal:", "").replace("Payoneer:", "").replace("Pioneer:", ""))
            val amount = parseAmount(m.group(2))
            val category = classifyCategory(sender, text, isIncome = true)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { wallet },
                rawMessage = text,
                amount = amount,
                currency = currency,
                type = "INCOME",
                counterparty = sender,
                suggestedCategory = category,
                timestamp = System.currentTimeMillis()
            )
        }

        // Pattern 4: Sent / Paid ... to/at ...
        // e.g. "PayPal: You paid $29.99 USD to Netflix."
        // e.g. "Payoneer Card: You paid $35.00 USD at AMAZON.COM on 15/10/26."
        val sentPattern1 = Pattern.compile(
            "(?:paid|sent)\\s+(?:a\\s+payment\\s+of\\s+)?(?:USD|EUR|GBP|KES|CAD|AUD|\\$|€|£)?\\s*([0-9,]+\\.?[0-9]*)\\s*(?:USD|EUR|GBP|KES|CAD|AUD)?\\s+(?:to|at)\\s+([A-Za-z0-9\\s'\\-\\.]+?)(?:\\s+on\\s+.*|\\.|$)",
            Pattern.CASE_INSENSITIVE
        )
        m = sentPattern1.matcher(text)
        if (m.find()) {
            val amount = parseAmount(m.group(1))
            val counterparty = cleanCounterparty(m.group(2))
            val category = classifyCategory(counterparty, text, isIncome = false)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { wallet },
                rawMessage = text,
                amount = amount,
                currency = currency,
                type = "EXPENSE",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = System.currentTimeMillis()
            )
        }

        // Pattern 5: Payment of ... to ... was approved / successful
        // e.g. "Payment of $25.00 USD to Canva from your Payoneer card was approved."
        val sentPattern2 = Pattern.compile(
            "(?:payment|transaction)\\s+of\\s+(?:USD|EUR|GBP|KES|CAD|AUD|\\$|€|£)?\\s*([0-9,]+\\.?[0-9]*)\\s*(?:USD|EUR|GBP|KES|CAD|AUD)?\\s+(?:to|at)\\s+([A-Za-z0-9\\s'\\-\\.]+?)\\s+(?:from.*)?(?:was approved|successful)",
            Pattern.CASE_INSENSITIVE
        )
        m = sentPattern2.matcher(text)
        if (m.find()) {
            val amount = parseAmount(m.group(1))
            val counterparty = cleanCounterparty(m.group(2))
            val category = classifyCategory(counterparty, text, isIncome = false)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { wallet },
                rawMessage = text,
                amount = amount,
                currency = currency,
                type = "EXPENSE",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = System.currentTimeMillis()
            )
        }

        return null
    }

    // -------------------------------------------------------------
    // BANK ALERTS PARSER (Equity, KCB, Co-op, NCBA, Stanbic, etc.)
    // -------------------------------------------------------------
    private fun parseBankAlert(text: String, senderLabel: String): ParsedTransaction? {
        // Bank Debit:
        // e.g. "A/C 123456789 debited with KES 1,500.00 on 15/10/26 at NAIVAS SUPERMARKET. Ref: TX123."
        // e.g. "Dear Customer, your A/C ... has been debited by KES 4,000 for KPLC PREPAID."
        val debitPattern = Pattern.compile(
            "(?:A/C|Acc(?:ount)?)\\s*[^\\s]+\\s+(?:has been\\s+)?debited\\s+(?:with|by)?\\s*(?:KES|Ksh|USD|EUR)?\\s*([0-9,]+\\.?[0-9]*).*?(?:at|to|for|paid to)\\s+([^\\.\\n,]+)",
            Pattern.CASE_INSENSITIVE
        )
        var matcher = debitPattern.matcher(text)
        if (matcher.find()) {
            val amount = parseAmount(matcher.group(1))
            val counterparty = cleanCounterparty(matcher.group(2))
            val ref = extractReference(text)
            val category = classifyCategory(counterparty, text, isIncome = false)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { "Bank Alert" },
                rawMessage = text,
                amount = amount,
                currency = "KES",
                type = "EXPENSE",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = System.currentTimeMillis()
            )
        }

        // Bank Credit:
        // e.g. "A/C 123456789 credited with KES 10,000.00 on 15/10/26 from SALARY. Ref: TX456."
        val creditPattern = Pattern.compile(
            "(?:A/C|Acc(?:ount)?)\\s*[^\\s]+\\s+(?:has been\\s+)?credited\\s+(?:with|by)?\\s*(?:KES|Ksh|USD|EUR)?\\s*([0-9,]+\\.?[0-9]*).*?(?:from|by)\\s+([^\\.\\n,]+)",
            Pattern.CASE_INSENSITIVE
        )
        matcher = creditPattern.matcher(text)
        if (matcher.find()) {
            val amount = parseAmount(matcher.group(1))
            val counterparty = cleanCounterparty(matcher.group(2))
            val ref = extractReference(text)
            val category = classifyCategory(counterparty, text, isIncome = true)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { "Bank Alert" },
                rawMessage = text,
                amount = amount,
                currency = "KES",
                type = "INCOME",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = System.currentTimeMillis()
            )
        }

        // KCB / Co-op payment: "Dear Customer, payment of KES 500.00 to TOTAL PETROL was successful."
        val paymentSuccessful = Pattern.compile(
            "payment of\\s*(?:KES|Ksh|USD)?\\s*([0-9,]+\\.?[0-9]*)\\s+to\\s+([^\\.\\n,]+)\\s+was successful",
            Pattern.CASE_INSENSITIVE
        )
        matcher = paymentSuccessful.matcher(text)
        if (matcher.find()) {
            val amount = parseAmount(matcher.group(1))
            val counterparty = cleanCounterparty(matcher.group(2))
            val ref = extractReference(text)
            val category = classifyCategory(counterparty, text, isIncome = false)
            return ParsedTransaction(
                referenceCode = ref,
                senderName = senderLabel.ifBlank { "Bank" },
                rawMessage = text,
                amount = amount,
                currency = "KES",
                type = "EXPENSE",
                counterparty = counterparty,
                suggestedCategory = category,
                timestamp = System.currentTimeMillis()
            )
        }

        return null
    }

    // -------------------------------------------------------------
    // GENERIC FINANCIAL NOTIFICATIONS
    // -------------------------------------------------------------
    private fun parseGeneric(text: String, senderLabel: String): ParsedTransaction? {
        // e.g. "Paid KSh 450 to QuickMart" or "Paid $25.00 to Steam"
        val genericPaid = Pattern.compile(
            "(?:Paid|Payment of)\\s*(?:KES|Ksh|\\$|€|£|UGX|TZS)?\\s*([0-9,]+\\.?[0-9]*)\\s+(?:to|at)\\s+([^\\.\\n,]+)",
            Pattern.CASE_INSENSITIVE
        )
        var matcher = genericPaid.matcher(text)
        if (matcher.find()) {
            val amount = parseAmount(matcher.group(1))
            if (amount > 0) {
                val counterparty = cleanCounterparty(matcher.group(2))
                val ref = extractReference(text)
                val category = classifyCategory(counterparty, text, isIncome = false)
                return ParsedTransaction(
                    referenceCode = ref,
                    senderName = senderLabel.ifBlank { "Message" },
                    rawMessage = text,
                    amount = amount,
                    currency = detectCurrency(text),
                    type = "EXPENSE",
                    counterparty = counterparty,
                    suggestedCategory = category,
                    timestamp = System.currentTimeMillis()
                )
            }
        }

        // Generic Received: "Received KSh 1,200 from Dad"
        val genericReceived = Pattern.compile(
            "(?:Received|Credit of)\\s*(?:KES|Ksh|\\$|€|£|UGX|TZS)?\\s*([0-9,]+\\.?[0-9]*)\\s+(?:from)\\s+([^\\.\\n,]+)",
            Pattern.CASE_INSENSITIVE
        )
        matcher = genericReceived.matcher(text)
        if (matcher.find()) {
            val amount = parseAmount(matcher.group(1))
            if (amount > 0) {
                val counterparty = cleanCounterparty(matcher.group(2))
                val ref = extractReference(text)
                val category = classifyCategory(counterparty, text, isIncome = true)
                return ParsedTransaction(
                    referenceCode = ref,
                    senderName = senderLabel.ifBlank { "Message" },
                    rawMessage = text,
                    amount = amount,
                    currency = detectCurrency(text),
                    type = "INCOME",
                    counterparty = counterparty,
                    suggestedCategory = category,
                    timestamp = System.currentTimeMillis()
                )
            }
        }

        return null
    }

    // -------------------------------------------------------------
    // SMART CATEGORY CLASSIFIER
    // -------------------------------------------------------------
    fun classifyCategory(counterparty: String, messageText: String, isIncome: Boolean): String {
        if (isIncome) {
            val lower = "$counterparty $messageText".lowercase(Locale.ROOT)
            return when {
                lower.contains("salary") || lower.contains("payroll") || lower.contains("wages") -> "Salary"
                lower.contains("freelance") || lower.contains("upwork") || lower.contains("fiverr") -> "Freelance"
                lower.contains("business") || lower.contains("client") || lower.contains("invoice") -> "Business"
                lower.contains("gift") -> "Gift"
                lower.contains("pocket money") || lower.contains("allowance") || lower.contains("dad") || lower.contains("mom") -> "Pocket Money"
                else -> "Other Income"
            }
        }

        val text = "$counterparty $messageText".lowercase(Locale.ROOT)

        return when {
            // Electricity
            text.contains("kplc") || text.contains("token") || text.contains("prepaid electricity") || text.contains("power") -> "Electricity"

            // Water
            text.contains("water") || text.contains("nawassco") || text.contains("nairobi water") -> "Water"

            // Rent
            text.contains("rent") || text.contains("landlord") || text.contains("caretaker") || text.contains("housing") || text.contains("properties") -> "Rent"

            // Food & Groceries
            text.contains("naivas") || text.contains("carrefour") || text.contains("quickmart") ||
            text.contains("chandarana") || text.contains("supermarket") || text.contains("groceries") ||
            text.contains("kfc") || text.contains("java") || text.contains("restaurant") ||
            text.contains("cafe") || text.contains("pizza") || text.contains("burger") ||
            text.contains("bakery") || text.contains("choma") || text.contains("butchery") ||
            text.contains("food") || text.contains("hotel") || text.contains("eats") || text.contains("glovo") -> "Food & Groceries"

            // Transport
            text.contains("uber") || text.contains("bolt") || text.contains("little") ||
            text.contains("total") || text.contains("shell") || text.contains("rubis") ||
            text.contains("fuel") || text.contains("petrol") || text.contains("oil") ||
            text.contains("matatu") || text.contains("fare") || text.contains("sacco") ||
            text.contains("easy coach") || text.contains("tahmeed") || text.contains("sgr") || text.contains("train") -> "Transport"

            // Airtime & Data
            text.contains("airtime") || text.contains("data bundle") || text.contains("safaricom data") ||
            text.contains("airtel airtime") || text.contains("telkom") -> "Airtime & Data"

            // Internet
            text.contains("wifi") || text.contains("internet") || text.contains("zuku") ||
            text.contains("faiba") || text.contains("safaricom fibre") || text.contains("poa") ||
            text.contains("liquid telecom") || text.contains("starlink") -> "Internet"

            // Education
            text.contains("school") || text.contains("university") || text.contains("college") ||
            text.contains("tuition") || text.contains("fees") || text.contains("academy") ||
            text.contains("bookshop") || text.contains("library") -> "Education"

            // Healthcare
            text.contains("hospital") || text.contains("pharmacy") || text.contains("chemist") ||
            text.contains("clinic") || text.contains("dental") || text.contains("doctor") ||
            text.contains("medical") || text.contains("laboratory") || text.contains("optician") -> "Healthcare"

            // Entertainment
            text.contains("cinema") || text.contains("imax") || text.contains("netflix") ||
            text.contains("spotify") || text.contains("dstv") || text.contains("showmax") ||
            text.contains("gotv") || text.contains("steam") || text.contains("playstation") -> "Entertainment"

            // Clothing
            text.contains("clothing") || text.contains("boutique") || text.contains("fashion") ||
            text.contains("shoes") || text.contains("apparel") || text.contains("tailor") -> "Clothing"

            // Savings & Investments
            text.contains("lock savings") || text.contains("m-shwari") || text.contains("kcb m-pesa") ||
            text.contains("chama") || text.contains("piggy") || text.contains("savings") -> "Savings"

            text.contains("invest") || text.contains("mmf") || text.contains("fund") ||
            text.contains("shares") || text.contains("bonds") || text.contains("unit trust") -> "Investments"

            else -> "Other Expenses"
        }
    }

    // -------------------------------------------------------------
    // HELPERS
    // -------------------------------------------------------------
    private fun parseAmount(str: String): Double {
        return try {
            str.replace(",", "").toDouble()
        } catch (_: Exception) {
            0.0
        }
    }

    private fun cleanCounterparty(raw: String): String {
        return raw.trim()
            .removeSuffix(".")
            .removeSuffix(",")
            .replace("\\s+".toRegex(), " ")
    }

    private fun detectSenderLabel(title: String?, packageName: String?, text: String): String {
        if (!title.isNullOrBlank()) {
            val tLower = title.lowercase(Locale.ROOT)
            if (tLower.contains("mpesa") || tLower.contains("m-pesa")) return "M-PESA"
            if (tLower.contains("airtel")) return "Airtel Money"
            if (tLower.contains("equity")) return "Equity Bank"
            if (tLower.contains("kcb")) return "KCB Bank"
            if (tLower.contains("co-op") || tLower.contains("coop")) return "Co-op Bank"
            if (tLower.contains("ncba") || tLower.contains("loop")) return "NCBA Bank"
            if (tLower.contains("paypal")) return "PayPal"
            if (tLower.contains("payoneer") || tLower.contains("pioneer")) return "Payoneer"
            if (tLower.contains("wise")) return "Wise"
            if (tLower.contains("whatsapp")) return "WhatsApp"
            if (tLower.contains("messages")) return "SMS"
            return title
        }

        if (!packageName.isNullOrBlank()) {
            val pLower = packageName.lowercase(Locale.ROOT)
            if (pLower.contains("paypal")) return "PayPal"
            if (pLower.contains("payoneer") || pLower.contains("pioneer")) return "Payoneer"
            if (pLower.contains("whatsapp")) return "WhatsApp"
            if (pLower.contains("messaging") || pLower.contains("sms") || pLower.contains("mms")) return "SMS"
            if (pLower.contains("mpesa") || pLower.contains("safaricom")) return "M-PESA"
        }

        if (text.contains("M-PESA", ignoreCase = true)) return "M-PESA"
        if (text.contains("Airtel", ignoreCase = true)) return "Airtel Money"
        if (text.contains("paypal", ignoreCase = true)) return "PayPal"
        if (text.contains("payoneer", ignoreCase = true) || text.contains("pioneer", ignoreCase = true)) return "Payoneer"
        if (text.contains("wise", ignoreCase = true)) return "Wise"
        return "Message"
    }

    private fun detectCurrency(text: String): String {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("$") || lower.contains("usd") -> "USD"
            lower.contains("€") || lower.contains("eur") -> "EUR"
            lower.contains("£") || lower.contains("gbp") -> "GBP"
            lower.contains("cad") -> "CAD"
            lower.contains("aud") -> "AUD"
            lower.contains("ugx") || lower.contains("ush") -> "UGX"
            lower.contains("tzs") || lower.contains("tsh") -> "TZS"
            lower.contains("rwf") -> "RWF"
            lower.contains("ngn") || lower.contains("₦") -> "NGN"
            else -> "KES"
        }
    }

   private val REF_PATTERN = Regex(
    """\b(?i:Ref(?:erence)?(?:\s*No\.?)?|Txn\s*ID|Trans(?:action)?\s*ID|Receipt\s*No\.?)\s*[:#.]?\s*((?=[A-Z]*[0-9])[A-Z0-9]{5,20})\b"""
)

private fun extractReference(text: String): String? =
    REF_PATTERN.find(text)?.groupValues?.get(1)

/** One stable duplicate-check key for both the notification reader and the SMS scan. */
fun dedupKey(p: ParsedTransaction): String {
    p.referenceCode?.let { return it }
    val normalized = p.rawMessage.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()
    val digest = java.security.MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray())
    return "MSG_" + digest.joinToString("") { "%02x".format(it) }.take(24)
}

    private fun parseDateTime(dateStr: String, timeStr: String): Long {
        return try {
            val fullStr = "$dateStr $timeStr".replace("\\s+".toRegex(), " ")
            val format = if (dateStr.split("/").getOrNull(2)?.length == 4) {
                SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.US)
            } else {
                SimpleDateFormat("dd/MM/yy hh:mm a", Locale.US)
            }
            format.parse(fullStr)?.time ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }
}
