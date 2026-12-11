package com.example.pesatrack.util

import kotlin.math.pow

enum class ContributionFrequency(
    val code: String,
    val label: String,
    val periodsPerYear: Double
) {
    WEEKLY("WEEKLY", "Weekly", 52.0),
    BIWEEKLY("BIWEEKLY", "Bi-Weekly", 26.0),
    MONTHLY("MONTHLY", "Monthly", 12.0),
    QUARTERLY("QUARTERLY", "Quarterly", 4.0);

    companion object {
        fun fromCode(code: String): ContributionFrequency =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: MONTHLY
    }
}

data class MmfFundPreset(
    val name: String,
    val defaultYieldPercent: Double,
    val note: String
)

data class SavingsHorizonProjection(
    val years: Int,
    val totalContributed: Double,
    val interestEarned: Double,
    val futureValue: Double,
    val monthlyPassiveIncome: Double
)

object SavingsGrowthHelper {

    val fundPresets = listOf(
        MmfFundPreset("Etica MMF", 17.0, "High-yield Money Market Fund"),
        MmfFundPreset("Ziidi MMF", 11.5, "Safaricom M-PESA Ziidi Money Market"),
        MmfFundPreset("Zimele MMF", 12.0, "Zimele Unit Trust Money Market"),
        MmfFundPreset("CIC MMF", 13.5, "CIC Asset Management MMF"),
        MmfFundPreset("Sanlam MMF", 13.0, "Sanlam Pesa+ Money Market"),
        MmfFundPreset("Britam MMF", 13.5, "Britam Money Market Fund"),
        MmfFundPreset("Genghis (Hela Imara)", 14.0, "Genghis Capital MMF"),
        MmfFundPreset("SIB Cash / Mansa-X", 15.0, "Standard Investment Bank"),
        MmfFundPreset("SACCO / Custom", 12.0, "Custom SACCO dividends or savings")
    )

    /**
     * Simulates compound growth over [yearsList] using the user's chosen periodic contribution,
     * starting balance, gross annual yield %, and optional 15% Kenya withholding tax on interest.
     */
    fun calculateProjections(
        startingBalance: Double,
        periodicContribution: Double,
        frequency: ContributionFrequency,
        annualYieldPercent: Double,
        applyWithholdingTax: Boolean = true,
        yearsList: List<Int> = listOf(1, 3, 5, 10)
    ): List<SavingsHorizonProjection> {
        val effectiveRate = (annualYieldPercent.coerceAtLeast(0.0) / 100.0) *
            if (applyWithholdingTax) 0.85 else 1.0
        val n = frequency.periodsPerYear
        val ratePerPeriod = effectiveRate / n

        return yearsList.map { years ->
            val totalPeriods = (n * years).toInt()
            val principal = startingBalance.coerceAtLeast(0.0) +
                (periodicContribution.coerceAtLeast(0.0) * totalPeriods)

            val fv = if (ratePerPeriod <= 0.0) {
                principal
            } else {
                val growthFactor = (1.0 + ratePerPeriod).pow(totalPeriods)
                (startingBalance.coerceAtLeast(0.0) * growthFactor) +
                    (periodicContribution.coerceAtLeast(0.0) * ((growthFactor - 1.0) / ratePerPeriod))
            }

            val interestEarned = (fv - principal).coerceAtLeast(0.0)
            val monthlyPassive = fv * (effectiveRate / 12.0)

            SavingsHorizonProjection(
                years = years,
                totalContributed = principal,
                interestEarned = interestEarned,
                futureValue = fv,
                monthlyPassiveIncome = monthlyPassive
            )
        }
    }
}
