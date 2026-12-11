package com.example.pesatrack.util

/**
 * Supported payment channels and banking institutions.
 */
enum class PaymentChannel(val displayName: String, val provider: String) {
    MPESA_REGISTERED("M-PESA (Send Money)", "Safaricom"),
    MPESA_PAYBILL("M-PESA Paybill", "Safaricom"),
    MPESA_BUY_GOODS("Buy Goods / Till (Free)", "Safaricom"),
    MPESA_OTHER_NETWORK("M-PESA to Airtel/Other", "Safaricom"),
    MPESA_AGENT_WITHDRAWAL("Agent Withdrawal", "Safaricom"),
    MPESA_ATM_WITHDRAWAL("ATM Withdrawal", "Safaricom"),
    EQUITY_TO_MPESA("Equity to M-PESA", "Equity Bank"),
    EQUITY_PESALINK("Equity to Any Bank (PesaLink)", "Equity Bank"),
    NCBA_TO_MPESA("NCBA to M-PESA", "NCBA Bank"),
    NCBA_PESALINK("NCBA to Any Bank (PesaLink)", "NCBA Bank")
}

data class TariffCalculationResult(
    val amount: Double,
    val transferFee: Double,
    val withdrawalFee: Double,
    val totalCostToSender: Double,
    val amountReceived: Double,
    val sendExactlyAmount: Double, // Amount to send so recipient withdraws exact requested cash
    val tariffOptimizationTip: String? = null
)

/**
 * Official Central Bank of Kenya (CBK) and Telco-gazetted transaction fee tables.
 */
object TariffHelper {

    /**
     * Calculates the full fee breakdown for a given amount and channel.
     */
    fun calculate(
        amount: Double,
        channel: PaymentChannel = PaymentChannel.MPESA_REGISTERED,
        isSendExactCash: Boolean = false
    ): TariffCalculationResult {
        if (amount <= 0.0) {
            return TariffCalculationResult(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, null)
        }

        // 1. Send Exactly Logic (Recipient gets exact cash after agent withdrawal)
        val withdrawalFeeForAmount = getMpesaAgentWithdrawalFee(amount)
        val sendExactlyAmount = amount + withdrawalFeeForAmount

        val effectiveAmount = if (isSendExactCash) sendExactlyAmount else amount

        // 2. Transfer Fee Calculation based on Selected Channel
        val transferFee = when (channel) {
            PaymentChannel.MPESA_REGISTERED -> getMpesaRegisteredFee(effectiveAmount)
            PaymentChannel.MPESA_PAYBILL -> getMpesaPaybillFee(effectiveAmount)
            PaymentChannel.MPESA_BUY_GOODS -> 0.0
            PaymentChannel.MPESA_OTHER_NETWORK -> getMpesaUnregisteredOtherNetworkFee(effectiveAmount)
            PaymentChannel.MPESA_AGENT_WITHDRAWAL -> getMpesaAgentWithdrawalFee(effectiveAmount)
            PaymentChannel.MPESA_ATM_WITHDRAWAL -> getMpesaAtmWithdrawalFee(effectiveAmount)
            PaymentChannel.EQUITY_TO_MPESA -> getEquityToMpesaFee(effectiveAmount)
            PaymentChannel.EQUITY_PESALINK -> getPesaLinkFee(effectiveAmount)
            PaymentChannel.NCBA_TO_MPESA -> getNcbaToMpesaFee(effectiveAmount)
            PaymentChannel.NCBA_PESALINK -> getPesaLinkFee(effectiveAmount)
        }

        val withdrawalFee = if (channel == PaymentChannel.MPESA_AGENT_WITHDRAWAL) transferFee else getMpesaAgentWithdrawalFee(effectiveAmount)
        val totalCost = effectiveAmount + transferFee
        val amountReceived = if (isSendExactCash) amount else (effectiveAmount - (if (channel == PaymentChannel.MPESA_AGENT_WITHDRAWAL) withdrawalFee else 0.0))

        // 3. Tariff Hack Optimizer (Detects if splitting or rounding saves money)
        val tip = detectTariffSavingsTip(effectiveAmount, channel, transferFee)

        return TariffCalculationResult(
            amount = effectiveAmount,
            transferFee = transferFee,
            withdrawalFee = withdrawalFee,
            totalCostToSender = totalCost,
            amountReceived = amountReceived,
            sendExactlyAmount = sendExactlyAmount,
            tariffOptimizationTip = tip
        )
    }

    // ==========================================
    // 1. SAFARICOM M-PESA OFFICIAL TARIFF BANDS
    // ==========================================

    /**
     * Safaricom M-PESA: Send Money to Registered Users
     */
    fun getMpesaRegisteredFee(amount: Double): Double = when {
        amount < 1.0 -> 0.0
        amount <= 100.0 -> 0.0
        amount <= 500.0 -> 7.0
        amount <= 1000.0 -> 13.0
        amount <= 1500.0 -> 23.0
        amount <= 2500.0 -> 33.0
        amount <= 3500.0 -> 53.0
        amount <= 5000.0 -> 57.0
        amount <= 7500.0 -> 78.0
        amount <= 10000.0 -> 90.0
        amount <= 15000.0 -> 100.0
        amount <= 20000.0 -> 105.0
        amount <= 25000.0 -> 110.0
        amount <= 30000.0 -> 110.0
        amount <= 35000.0 -> 110.0
        amount <= 40000.0 -> 110.0
        amount <= 45000.0 -> 110.0
        amount <= 50000.0 -> 110.0
        amount <= 70000.0 -> 110.0
        amount <= 150000.0 -> 110.0
        amount <= 250000.0 -> 110.0
        else -> 110.0
    }

    /**
     * Safaricom M-PESA: Customer Paybill Charges (varies slightly by merchant tariff model)
     */
    fun getMpesaPaybillFee(amount: Double): Double = when {
        amount < 1.0 -> 0.0
        amount <= 100.0 -> 0.0
        amount <= 500.0 -> 5.0
        amount <= 1000.0 -> 10.0
        amount <= 1500.0 -> 18.0
        amount <= 2500.0 -> 25.0
        amount <= 3500.0 -> 34.0
        amount <= 5000.0 -> 45.0
        amount <= 7500.0 -> 60.0
        amount <= 10000.0 -> 75.0
        amount <= 15000.0 -> 85.0
        amount <= 20000.0 -> 95.0
        else -> 105.0
    }

    /**
     * Safaricom M-PESA: Send Money to Unregistered / Other Mobile Networks (Airtel)
     */
    fun getMpesaUnregisteredOtherNetworkFee(amount: Double): Double = when {
        amount <= 100.0 -> 0.0
        amount <= 500.0 -> 12.0
        amount <= 1000.0 -> 19.0
        amount <= 1500.0 -> 29.0
        amount <= 2500.0 -> 42.0
        amount <= 3500.0 -> 64.0
        amount <= 5000.0 -> 70.0
        amount <= 7500.0 -> 93.0
        amount <= 10000.0 -> 110.0
        amount <= 15000.0 -> 135.0
        amount <= 20000.0 -> 150.0
        amount <= 35000.0 -> 180.0
        amount <= 50000.0 -> 205.0
        amount <= 250000.0 -> 210.0
        else -> 210.0
    }

    /**
     * Safaricom M-PESA: Withdraw Cash at M-PESA Agent
     */
    fun getMpesaAgentWithdrawalFee(amount: Double): Double = when {
        amount <= 49.0 -> 0.0
        amount <= 100.0 -> 11.0
        amount <= 500.0 -> 29.0
        amount <= 1000.0 -> 29.0
        amount <= 1500.0 -> 29.0
        amount <= 2500.0 -> 29.0
        amount <= 3500.0 -> 52.0
        amount <= 5000.0 -> 69.0
        amount <= 7500.0 -> 87.0
        amount <= 10000.0 -> 115.0
        amount <= 15000.0 -> 167.0
        amount <= 20000.0 -> 185.0
        amount <= 35000.0 -> 197.0
        amount <= 50000.0 -> 278.0
        amount <= 250000.0 -> 309.0
        else -> 309.0
    }

    /**
     * Safaricom M-PESA: Withdraw Cash at ATM
     */
    fun getMpesaAtmWithdrawalFee(amount: Double): Double = when {
        amount <= 2500.0 -> 35.0
        amount <= 5000.0 -> 69.0
        amount <= 10000.0 -> 115.0
        amount <= 15000.0 -> 175.0
        amount <= 20000.0 -> 200.0
        amount <= 35000.0 -> 203.0
        else -> 203.0
    }

    // ==========================================
    // 2. BANK TARIFFS (EQUITY & NCBA & PESALINK)
    // ==========================================

    /**
     * Equity Bank to M-PESA (B2C) Tariffs
     */
    fun getEquityToMpesaFee(amount: Double): Double = when {
        amount <= 100.0 -> 0.0
        amount <= 500.0 -> 6.50
        amount <= 1000.0 -> 11.00
        amount <= 1500.0 -> 16.50
        amount <= 2500.0 -> 23.50
        amount <= 5000.0 -> 38.00
        amount <= 10000.0 -> 55.00
        amount <= 20000.0 -> 65.00
        amount <= 50000.0 -> 75.00
        amount <= 70000.0 -> 80.00
        else -> 85.00
    }

    /**
     * NCBA to M-PESA (B2C) Tariffs
     */
    fun getNcbaToMpesaFee(amount: Double): Double = when {
        amount <= 100.0 -> 0.0
        amount <= 500.0 -> 7.00
        amount <= 1000.0 -> 12.00
        amount <= 2500.0 -> 25.00
        amount <= 5000.0 -> 40.00
        amount <= 10000.0 -> 60.00
        amount <= 20000.0 -> 70.00
        amount <= 50000.0 -> 80.00
        else -> 90.00
    }

    /**
     * Interbank PesaLink Transfer Tariffs (Kenya Bankers Association Standard)
     */
    fun getPesaLinkFee(amount: Double): Double = when {
        amount <= 500.0 -> 10.0
        amount <= 10000.0 -> 30.0
        amount <= 50000.0 -> 55.0
        amount <= 100000.0 -> 75.0
        amount <= 500000.0 -> 100.0
        else -> 150.0
    }

    // ==========================================
    // 3. TARIFF SAVINGS HACK DETECTOR
    // ==========================================

    private fun detectTariffSavingsTip(amount: Double, channel: PaymentChannel, currentFee: Double): String? {
        if (channel != PaymentChannel.MPESA_REGISTERED) return null

        // Detect amounts that just crossed into a higher band
        return when {
            amount in 101.0..120.0 -> "💡 Pro-Tip: Under KES 100 is 100% FREE! If paying KES ${amount.toInt()}, consider sending KES 100 now to pay KES 0 in fee."
            amount in 1001.0..1050.0 -> "💡 Pro-Tip: KES 1,000 has a fee of KES 13 (vs KES $currentFee for KES ${amount.toInt()}). Splitting saves money!"
            amount in 501.0..520.0 -> "💡 Pro-Tip: Up to KES 500 fee is only KES 7 (vs KES $currentFee)."
            else -> null
        }
    }
}
