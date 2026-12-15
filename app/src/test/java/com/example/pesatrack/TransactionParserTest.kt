package com.example.pesatrack

import com.example.pesatrack.util.TransactionParser
import org.junit.Assert.*
import org.junit.Test

class TransactionParserTest {

    @Test
    fun testMpesaSendMoney() {
        val message = "QA12BC34DE Confirmed. Ksh500.00 sent to JOHN DOE 0712345678 on 15/10/26 at 11:30 AM. New M-PESA balance is Ksh1,250.00."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals("QA12BC34DE", result?.referenceCode)
        assertEquals(500.0, result?.amount ?: 0.0, 0.001)
        assertEquals("EXPENSE", result?.type)
        assertEquals("JOHN DOE", result?.counterparty)
        assertEquals("Other Expenses", result?.suggestedCategory)
    }

    @Test
    fun testMpesaPaybillKplc() {
        val message = "QA12BC34DG Confirmed. Ksh1,200.00 paid to KPLC PREPAID for account 12345678901 on 15/10/26 at 1:45 PM. New M-PESA balance is Ksh50.00."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals("QA12BC34DG", result?.referenceCode)
        assertEquals(1200.0, result?.amount ?: 0.0, 0.001)
        assertEquals("EXPENSE", result?.type)
        assertTrue(result?.counterparty?.contains("KPLC PREPAID") == true)
        assertEquals("Electricity", result?.suggestedCategory)
    }

    @Test
    fun testMpesaBuyGoodsNaivas() {
        val message = "QA12BC34DF Confirmed. Ksh850.00 paid to NAIVAS SUPERMARKET. on 15/10/26 at 4:20 PM. New M-PESA balance is Ksh3,900.00."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals("QA12BC34DF", result?.referenceCode)
        assertEquals(850.0, result?.amount ?: 0.0, 0.001)
        assertEquals("EXPENSE", result?.type)
        assertEquals("NAIVAS SUPERMARKET", result?.counterparty)
        assertEquals("Food & Groceries", result?.suggestedCategory)
    }

    @Test
    fun testMpesaReceivedMoney() {
        val message = "QA12BC34DH Confirmed. You have received Ksh3,500.00 from JANE DOE 0798765432 on 15/10/26 at 9:15 AM."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals("QA12BC34DH", result?.referenceCode)
        assertEquals(3500.0, result?.amount ?: 0.0, 0.001)
        assertEquals("INCOME", result?.type)
        assertEquals("JANE DOE", result?.counterparty)
    }

    @Test
    fun testMpesaAirtime() {
        val message = "QA12BC34DI Confirmed. You bought Ksh100.00 of airtime for 0712345678 on 15/10/26 at 8:00 AM."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals("QA12BC34DI", result?.referenceCode)
        assertEquals(100.0, result?.amount ?: 0.0, 0.001)
        assertEquals("EXPENSE", result?.type)
        assertEquals("Airtime & Data", result?.suggestedCategory)
    }

    @Test
    fun testBankDebitAlert() {
        val message = "A/C 123456789 debited with KES 2,500.00 on 15/10/26 at TOTAL PETROL. Ref: TX998."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals(2500.0, result?.amount ?: 0.0, 0.001)
        assertEquals("EXPENSE", result?.type)
        assertEquals("Transport", result?.suggestedCategory)
    }

    @Test
    fun testAirtelMoneySend() {
        val message = "Airtel Money Trans ID: AM7890. You have sent Ksh750 to PETER KAMAU on 15/10/26."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals("AM7890", result?.referenceCode)
        assertEquals(750.0, result?.amount ?: 0.0, 0.001)
        assertEquals("EXPENSE", result?.type)
        assertEquals("PETER KAMAU", result?.counterparty)
    }

    @Test
    fun testMmfDeposit() {
        val message = "Confirmed. Ksh5,000.00 received into your CIC Money Market Fund account 12345 on 15/10/26. Ref: CIC9911."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals(5000.0, result?.amount ?: 0.0, 0.001)
        assertEquals("SAVINGS", result?.type)
        assertEquals("CIC MMF", result?.counterparty)
    }

    @Test
    fun testMmfInterestCredit() {
        val message = "Dear Customer, daily interest of KES 42.50 has been credited to your Sanlam Money Market Fund account. Ref: SN12345."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals(42.50, result?.amount ?: 0.0, 0.001)
        assertEquals("INCOME", result?.type)
        assertTrue(result?.counterparty?.contains("Sanlam MMF") == true)
        assertEquals("Investments", result?.suggestedCategory)
    }

    @Test
    fun testPaypalReceived() {
        val message = "PayPal: You received $150.00 USD from John Doe. Ref: 1AB23456CD."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals(150.0, result?.amount ?: 0.0, 0.001)
        assertEquals("USD", result?.currency)
        assertEquals("INCOME", result?.type)
        assertEquals("John Doe", result?.counterparty)
        assertEquals("1AB23456CD", result?.referenceCode)
        assertEquals("PayPal", result?.senderName)
    }

    @Test
    fun testPaypalPaid() {
        val message = "PayPal: You paid $29.99 USD to Netflix. Ref: PP9988."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals(29.99, result?.amount ?: 0.0, 0.001)
        assertEquals("USD", result?.currency)
        assertEquals("EXPENSE", result?.type)
        assertEquals("Netflix", result?.counterparty)
        assertEquals("Entertainment", result?.suggestedCategory)
    }

    @Test
    fun testPayoneerReceivedFromUpwork() {
        val message = "Payoneer: Payment of 500.00 USD from Upwork Escrow Inc. has been received into your account. Ref: PAY9911."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals(500.0, result?.amount ?: 0.0, 0.001)
        assertEquals("USD", result?.currency)
        assertEquals("INCOME", result?.type)
        assertEquals("Upwork Escrow Inc", result?.counterparty)
        assertEquals("PAY9911", result?.referenceCode)
        assertEquals("Freelance", result?.suggestedCategory)
    }

    @Test
    fun testPayoneerCardPayment() {
        val message = "Payment of $25.00 USD to Canva from your Payoneer card was approved. Ref: PC1122."
        val result = TransactionParser.parse(message)

        assertNotNull(result)
        assertEquals(25.0, result?.amount ?: 0.0, 0.001)
        assertEquals("USD", result?.currency)
        assertEquals("EXPENSE", result?.type)
        assertEquals("Canva", result?.counterparty)
    }

    @Test
    fun referenceIgnoresWordsLikeTransaction() {
        val r = TransactionParser.parse("Dear Customer, your A/C 0123 has been debited by KES 4,000 for KPLC PREPAID. Transaction cost KES 30")
        assertNull(r?.referenceCode)
    }

    @Test
    fun referenceReadsRealLabel() {
        val r = TransactionParser.parse("A/C 123456789 credited with KES 10,000.00 on 15/10/26 from SALARY. Ref: TX456.")
        assertEquals("TX456", r?.referenceCode)
    }

    @Test
    fun mpesaSendMaskedPhone() {
        val r = TransactionParser.parse("TL12ABC345 Confirmed. Ksh500.00 sent to JOHN DOE 0712***678 on 11/12/26 at 3:00 PM. New M-PESA balance is Ksh1,000.00.")
        assertEquals("EXPENSE", r?.type); assertEquals("JOHN DOE", r?.counterparty); assertEquals(500.0, r?.amount ?: 0.0, 0.001)
    }

    @Test
    fun mpesaRealPaybillWording() {
        val r = TransactionParser.parse("TL12ABC346 Confirmed. Ksh1,200.00 sent to KPLC PREPAID for account 12345678901 on 11/12/26 at 1:45 PM.")
        assertEquals("KPLC PREPAID (12345678901)", r?.counterparty); assertEquals("Electricity", r?.suggestedCategory)
    }

    @Test
    fun mpesaReceivedFromBusiness() {
        val r = TransactionParser.parse("TL12ABC347 Confirmed.You have received Ksh2,000.00 from EQUITY BULK ACCOUNT 300600 on 11/12/26 at 9:00 AM New M-PESA balance is Ksh3,000.00.")
        assertEquals("INCOME", r?.type); assertEquals("EQUITY BULK ACCOUNT", r?.counterparty)
    }

    @Test
    fun usdConvertsToKes() {
        val rates = mapOf("USD" to 1.0, "KES" to 129.0)
        val r = com.example.pesatrack.util.CurrencyExchangeHelper.convert(10.0, "USD", "KES", rates)
        assertEquals(1290.0, r.convertedAmount, 0.001)
    }

    // ---------- Step 5: trusted senders ----------
    private val mpesaText = "QK12ABC345 Confirmed. Ksh500.00 sent to JOHN DOE 0712345678 on 15/12/26 at 10:15 AM. New M-PESA balance is Ksh1,000.00."

    @Test
    fun whatsappChatIsIgnored() {
        assertFalse(TransactionParser.isPotentialFinancialMessage(mpesaText, "John", "com.whatsapp"))
    }

    @Test
    fun mpesaSmsInMessagesAppIsRead() {
        assertTrue(TransactionParser.isPotentialFinancialMessage(mpesaText, "MPESA", "com.google.android.apps.messaging"))
    }

    @Test
    fun fakeMpesaFromPhoneNumberIsIgnored() {
        assertFalse(TransactionParser.isPotentialFinancialMessage(mpesaText, "+254712345678", "com.google.android.apps.messaging"))
    }

    @Test
    fun smsScanAcceptsBusinessSender() {
        assertTrue(TransactionParser.isPotentialFinancialMessage(mpesaText, "MPESA", null))
    }

    @Test
    fun smsScanRejectsPersonalNumber() {
        assertFalse(TransactionParser.isPotentialFinancialMessage(mpesaText, "0712345678", null))
    }

    @Test
    fun bankAppNotificationIsRead() {
        assertTrue(TransactionParser.isPotentialFinancialMessage("Your account was debited KES 1,200", "Transaction alert", "ke.co.equitybank.oneequity"))
    }

    @Test
    fun paypalEmailInGmailIsRead() {
        assertTrue(TransactionParser.isPotentialFinancialMessage("You received a payment of \$50.00 USD", "PayPal", "com.google.android.gm"))
    }

    @Test
    fun friendsEmailIsIgnored() {
        assertFalse(TransactionParser.isPotentialFinancialMessage("Here is the Ksh 500 for lunch", "John Kamau", "com.google.android.gm"))
    }

    @Test
    fun contactWithBankLikeNameIsNotTrusted() {
        assertFalse(TransactionParser.isPotentialFinancialMessage(mpesaText, "Cicily", "com.samsung.android.messaging"))
    }

    @Test
    fun shortCodeSenderIsTrusted() {
        assertTrue(TransactionParser.isPotentialFinancialMessage(mpesaText, "40404", "com.samsung.android.messaging"))
    }
}
