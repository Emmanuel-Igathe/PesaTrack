package com.example.pesatrack.util

import android.util.Log
import com.example.pesatrack.data.preferences.Currencies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class FxQuoteResult(
    val fromCode: String,
    val toCode: String,
    val inputAmount: Double,
    val convertedAmount: Double,
    val unitRate: Double,
    val inverseRate: Double,
    val payouts: List<RemittancePayoutEstimate>,
    val invoiceGrossNeeded: Double
)

data class RemittancePayoutEstimate(
    val providerName: String,
    val feeNote: String,
    val netReceivedInTarget: Double,
    val feeLostInTarget: Double,
    val isBestOption: Boolean = false
)

/**
 * Provides currency conversion across all supported currencies using live FX rates
 * from open.er-api.com (no API key required) with a built-in offline fallback table.
 */
object CurrencyExchangeHelper {

    private const val TAG = "CurrencyExchangeHelper"
    private const val FX_ENDPOINT = "https://open.er-api.com/v6/latest/USD"

    /**
     * Baseline USD-anchored rates used if the device is offline and has no cached rates yet.
     */
    val defaultUsdRates: Map<String, Double> = mapOf(
        "USD" to 1.0,
        "KES" to 129.50,
        "UGX" to 3680.0,
        "TZS" to 2640.0,
        "RWF" to 1365.0,
        "NGN" to 1650.0,
        "GHS" to 15.80,
        "ZAR" to 18.10,
        "GBP" to 0.79,
        "EUR" to 0.94,
        "CAD" to 1.40,
        "INR" to 84.40,
        "AUD" to 1.53
    )

    /**
     * Fetches fresh USD-based FX rates and returns (ratesMap, rawJson) on success.
     */
    suspend fun fetchLiveRates(): Result<Pair<Map<String, Double>, String>> = withContext(Dispatchers.IO) {
        try {
            val url = URL(FX_ENDPOINT)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
            }
            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                return@withContext Result.failure(Exception("FX server returned HTTP $responseCode"))
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val ratesObj = json.getJSONObject("rates")

            val parsed = mutableMapOf<String, Double>()
            Currencies.list.forEach { info ->
                if (ratesObj.has(info.code)) {
                    parsed[info.code] = ratesObj.getDouble(info.code)
                }
            }
            if (parsed.isEmpty()) {
                return@withContext Result.failure(Exception("No supported currencies in FX response"))
            }

            val outJson = JSONObject()
            parsed.forEach { (k, v) -> outJson.put(k, v) }
            Result.success(Pair(parsed, outJson.toString()))
        } catch (e: Exception) {
            Log.w(TAG, "Unable to fetch live FX rates: ${e.message}")
            Result.failure(e)
        }
    }

    fun parseCachedRates(rawJson: String): Map<String, Double> {
        if (rawJson.isBlank()) return defaultUsdRates
        return try {
            val json = JSONObject(rawJson)
            val map = defaultUsdRates.toMutableMap()
            json.keys().forEach { key ->
                map[key] = json.optDouble(key, map[key] ?: 1.0)
            }
            map
        } catch (_: Exception) {
            defaultUsdRates
        }
    }

    /**
     * Converts [amount] from [fromCode] to [toCode], or computes the gross [fromCode] invoice
     * needed when [isReverseTargetNet] is true (where [amount] represents desired net [toCode]).
     */
    fun convert(
        amount: Double,
        fromCode: String,
        toCode: String,
        usdRates: Map<String, Double>,
        isReverseTargetNet: Boolean = false
    ): FxQuoteResult {
        val fromPerUsd = usdRates[fromCode] ?: defaultUsdRates[fromCode] ?: 1.0
        val toPerUsd = usdRates[toCode] ?: defaultUsdRates[toCode] ?: 1.0

        val unitRate = toPerUsd / fromPerUsd
        val inverseRate = if (unitRate > 0.0) 1.0 / unitRate else 0.0

        if (amount <= 0.0) {
            return FxQuoteResult(
                fromCode = fromCode,
                toCode = toCode,
                inputAmount = 0.0,
                convertedAmount = 0.0,
                unitRate = unitRate,
                inverseRate = inverseRate,
                payouts = emptyList(),
                invoiceGrossNeeded = 0.0
            )
        }

        // In reverse mode, user entered the net amount they want to receive in `toCode` (via standard ~3.5% gateway fee)
        val rawMidMarketInTarget = if (isReverseTargetNet) amount else amount * unitRate
        val effectiveSourceAmount = if (isReverseTargetNet) {
            val grossTarget = amount / (1.0 - 0.035)
            grossTarget * inverseRate
        } else {
            amount
        }
        val invoiceGrossNeeded = (amount / (1.0 - 0.035)) * inverseRate

        // Typical international payout/withdrawal estimates
        val baseGrossTarget = effectiveSourceAmount * unitRate
        val wiseNet = baseGrossTarget * (1.0 - 0.008) // ~0.8% mid-market spread/fee
        val payoneerNet = (baseGrossTarget * (1.0 - 0.02)) - (3.0 * toPerUsd).coerceAtMost(baseGrossTarget * 0.25)
        val paypalNet = baseGrossTarget * (1.0 - 0.035) // ~3.5% FX + withdrawal spread
        val wireFlatFeeInTarget = 25.0 * toPerUsd
        val wireNet = (baseGrossTarget * (1.0 - 0.015) - wireFlatFeeInTarget).coerceAtLeast(0.0)

        val candidates = listOf(
            RemittancePayoutEstimate("Wise", "~0.8% low fee, mid-market FX", wiseNet, (baseGrossTarget - wiseNet).coerceAtLeast(0.0)),
            RemittancePayoutEstimate("Payoneer", "~2% FX + \$3 withdrawal", payoneerNet.coerceAtLeast(0.0), (baseGrossTarget - payoneerNet.coerceAtLeast(0.0)).coerceAtLeast(0.0)),
            RemittancePayoutEstimate("PayPal", "~3.5% FX & M-PESA/Bank spread", paypalNet, (baseGrossTarget - paypalNet).coerceAtLeast(0.0)),
            RemittancePayoutEstimate("SWIFT Bank Wire", "~\$25 flat + 1.5% spread", wireNet, (baseGrossTarget - wireNet).coerceAtLeast(0.0))
        )
        val bestAmount = candidates.maxOfOrNull { it.netReceivedInTarget } ?: 0.0
        val taggedPayouts = candidates.map { it.copy(isBestOption = it.netReceivedInTarget >= bestAmount - 0.01 && bestAmount > 0.0) }

        return FxQuoteResult(
            fromCode = fromCode,
            toCode = toCode,
            inputAmount = effectiveSourceAmount,
            convertedAmount = rawMidMarketInTarget,
            unitRate = unitRate,
            inverseRate = inverseRate,
            payouts = taggedPayouts,
            invoiceGrossNeeded = invoiceGrossNeeded
        )
    }
}
