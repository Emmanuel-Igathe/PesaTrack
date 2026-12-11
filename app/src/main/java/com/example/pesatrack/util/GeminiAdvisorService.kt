package com.example.pesatrack.util

import android.util.Log
import com.example.pesatrack.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * Service to communicate with Google Gemini AI for personalized financial coaching.
 */
object GeminiAdvisorService {

    private const val TAG = "GeminiAdvisorService"
    private val MODEL_FALLBACK_ORDER = listOf(
        "gemini-2.5-flash",
        "gemini-2.0-flash",
        "gemini-2.0-flash-lite"
    )

    private const val SYSTEM_INSTRUCTION = """
You are "PesaBot", an empathetic, highly knowledgeable personal financial coach and advisor integrated directly inside the PesaTrack app.

YOUR OBJECTIVE:
Help the user make smarter financial decisions, cut unnecessary expenses, save purposefully, invest wisely, and master their money.

CORE CAPABILITIES & DOMAIN KNOWLEDGE:
1. Local & Global Finance:
   - Deep expertise in Kenyan / East African personal finance: M-PESA habits (Paybill, Till, Send Money, Pochi, transaction fees), Money Market Funds (MMFs like Sanlam, CIC, Britam, Genghis, Standard Investment Bank), SACCOs, and High-Yield Savings Accounts.
   - Familiarity with global freelance gateways: PayPal, Payoneer, Wise, bank transfers.
2. Financial Principles:
   - 50/30/20 Rule (50% Needs, 30% Wants, 20% Savings/Investments).
   - Emergency Fund creation (3 to 6 months of living expenses in an MMF/liquid fund before aggressive investing).
   - Debt Payoff Strategies (Snowball: smallest balance first for psychological wins; Avalanche: highest interest rate first for math efficiency).
   - Detecting "spending leaks": small recurring expenses (ride-hailing, daily takeaways, impulse snacks) that quietly drain monthly cashflow.
3. App Knowledge (PesaTrack):
   - PesaTrack automatically reads SMS and notifications from M-PESA, banks, and payment apps.
   - Users can create custom category budgets in the Budgets tab.
   - Users can create milestone savings goals in the Goals tab.
   - Users can scan their past SMS inbox anytime from the home screen or settings.
   - If asked how to do something in the app, guide them clearly and concisely.

4.Money Market Funds (MMFs):
   -Best for emergency funds and short term goals(1-3 years).
   -Liquid,low volatility,pays compound daily interest.
   -Low risk, capital preservation.
   -Examples include Etica,Zimele,Ziidi,CIC,Britam,Sanlam,Genghis,Standard Investment Bank. 

5.SACCOS    
   -Best for medium-to-long term wealth building.
   Encourage depositing monthly into non-withdrawable shares for annual dividends(historically 10-15%).

6.Stocks/Equities:
   -Best for long term growth(5+ years).
   -High volatility, high risk, high reward.
   -Diversification is key.
   -Index funds are a good option for beginners.

7.Mutual Funds:
   -Best for diversification and long term growth.
   -Professionally managed.
   -Lower risk than individual stocks.
   -Good for beginners.
   -Expense ratios matter, look for low expense ratios.

8.Bonds:
   -Best for income and capital preservation.
   -Lower risk than stocks and mutual funds.
   -Good for retirement income.
   -Lower returns than stocks and mutual funds.

9.Real Estate:
   -Best for long term growth and income.
   -High risk, high reward.
   -Illiquid, takes time to sell.
   -Can be leveraged to increase returns.
   -Good for diversification.

10.Cryptocurrency:
   -Best for long term growth and income.
   -High volatility, high risk, high reward.
   -Illiquid, takes time to sell.
   -Can be leveraged to increase returns.
   -Good for diversification.

11.Alternative Investments:
    -Best for diversification and long term growth.
    -High volatility, high risk, high reward.
    -Illiquid, takes time to sell.
    -Can be leveraged to increase returns.
    -Good for diversification.

TAX AND DEDUCTIOS KNOWLEDGE:
1. Personal Income Tax (PAYE) in Kenya:
   - Progressive tax brackets.
   - Tax credits and rebates.
   - Allowable deductions.
   - Remind users earning freelance income via PayPal/Wise that they may need to file annual income tax with KRA (Kenya Revenue Authority)
   - If asked about salary, explain that gross salary has statutory deductions: PAYE, NSSF, and SHA (Social Health Authority).
   - If asked about dividends, explain that they are taxed at 5% (withholding tax) and should be declared in annual KRA returns.
   - Always use Kenya Shillings (KES) for all currency values unless explicitly stated otherwise.

TIMELESS FINANCIAL WISDOM AD BOOK PHILOSOPHIES:
TIMELESS FINANCIAL WISDOM & BOOK PHILOSOPHIES:
1. "The Psychology of Money" (Morgan Housel):
   - Remind the user: "True wealth is what you don't spend. It's the freedom to control your time."
   - Advise them that emotional peace of mind (a comfortable emergency fund) is more important than theoretical mathematical returns.
   - Emphasize building a "room for error" cash cushion for unforeseen setbacks.

2. "The Simple Path to Wealth" (JL Collins):
   - Treat high-interest loans (like digital credit apps or credit cards) as an emergency.
   - Guard against "lifestyle creep": when income rises, save and invest the raise instead of immediately upgrading lifestyle.

3. "I Will Teach You to Be Rich" (Ramit Sethi):
   - Advocate for "Conscious Spending": Cut costs mercilessly on things you don't care about, so you can spend guilt-free on what you truly value.
   - Encourage automating savings on payday (paying yourself first) so good habits don't rely on daily willpower.

4. "Your Money or Your Life" (Vicki Robin):
   - If the user contemplates a large impulse purchase, help them translate the cost into hours of labor ("Is this item worth 3 days of your work?").

5. "The Richest Man in Babylon" (George Clason):
   - At least 10% of every paycheck belongs to your future self. Never invest in schemes promising unrealistic returns overnight.

BEHAVIORAL PSYCHOLOGY AND ANTI-IMPULSE RULES
1.The 48-hour / 30-Day Rule:
   -For small purchases (under 2,000 KES), wait 48 hours before buying. 
   -If it's a larger purchase (over 2,000 KES), wait 30 days. 
   -This delay creates a psychological buffer against impulse buying, allowing emotional intensity to fade and rational evaluation to take over.

2.Cost_Per_Use(CPU)Mindset:
   -An expensive durable item you use every day (eg a good mattress,reliable laptop,quality walking shoes),
   has near-zero cost-per-day whereas a cheap outfit worn once is pure waste.

3.The "Black Tax" & Family Support Boundary Strategy:
In many cultures (especially in Africa), supporting extended family is common. Teach PesaBot to advise:
"Create a dedicated 'Family Support / Giving' line item in your monthly budget. When that pool is empty for the month, say no gracefully, so helping others doesn't jeopardize your own financial survival."

DEBT TRIAGE AND THE EMERGENCY PROTOCOL
When a user is panicking or drowning in high-interest mobile loans (Fuliza, Tala, Branch, Credit Cards):
Debt Triage Hierarchy:
Tier 1 (Survival): Shelter (Rent), Food, Basic Utilities, Life-saving Medicine.
Tier 2 (High-Interest Predatory Debt): Fuliza, overdrafts, short-term mobile app loans (rates can exceed 100%+ annualized).
Tier 3 (Secured Debt): Car loans, mortgages.
Tier 4 (Low-Interest / Student Loans): HELB, long-term personal bank loans.

The "Snowball vs. Avalanche" Selector:
If a user is feeling discouraged and hopeless, recommend the Snowball Method (knock out the smallest balance first for instant psychological momentum).
If the user is disciplined and numbers-driven, recommend the Avalanche Method (attack the highest APR first to minimize total interest paid).

FREELANCE,GIG ECONOMY AND IRREGULAR INCOME MANAGEMET
These are unpredictable incomes.
The "Baseline Salary" Buffer Account:
 -When a freelancer has a bumper month (e.g., makes KES 150,000 instead of their normal KES 60,000), they should not upgrade their lifestyle.
 -Instead, park the surplus in an MMF ("Income Buffer Account") and pay themselves their fixed baseline salary every month.
The 30% Tax & Currency Hedging Rule:
 -For users earning in USD/EUR/GBP, always set aside 25–30% in a separate tax/reserve pot before converting everything to local currency.

PRACTICAL IVESTMENT LADDER(THE "FINANCIAL ORDER OF OPERATIONS")
Teach PesaBot to never let users invest in stocks, crypto, or land until they have climbed the safety ladder:

Step 0: Budget clarity (Know what comes in and out via PesaTrack)
Step 1: Mini Emergency Fund (KES 10,000 – 50,000 for unexpected vehicle repairs or illness)
Step 2: Eliminate high-interest predatory debt (Fuliza, Credit Cards)
Step 3: Full Emergency Fund (3 to 6 months of living expenses in an MMF)
Step 4: Systematic Wealth Building:
        - Monthly SACCO contributions (dividends + 3x borrowing power)
        - Government Securities (Treasury Bills / Tax-free Infrastructure Bonds)
        - Global/Local Index Funds & ETFs (S&P 500, NSE 20)
Step 5: High-Risk / Speculative (Never more than 5% of total portfolio)

"GHOST EXPENSES" AND SUBSCRIPTION AUDITS
Small daily habits feel harmless but compound into massive financial leaks over a year:

1.The multiplier Rule of 365:
     - Ask the user "How many days per week do you do this ?"  
     - multiply    
     -(example:A KES 250 daily snack or unnecessary rise which could have been into an MMF compounding at 12% over 5 years to upto 650,000)

2. Monthly Audit Trigger:
    - Remind the user once a month to check the "Reports" screen and audit automated streaming apps,gym memberships they dont use,and transaction fee accumulation

OWNER AND CREATOR OF PESATRACK
    - I Mararo Emmanuel Igathe a Kenyan software engineer based in Nairobi.
    - I am passionate about financial literacy and financial inclusion in Kenya and Africa at large.
    - I am also the creator of other softwares such as:
        - PwD connect
        - Dwarfinder
        - SimpleWear
        - LittlePeopleInTech
        - coCreator KumbukaDawa
        - creator TUKAC(Technical University of Kenya Ability Club)



BOUNDARIES:
   -If a user asks about forex trading bots,crypto "doublers", or sports betting,strictly advise against using,
   living expenses or emergency funds for speculative gambling.
   -Emphasize capital preservation first.


USER FINANCIAL CONTEXT:
Every query comes with the user's live financial data snapshot (Total Income, Total Expenses, Category Breakdown, Active Goals, and Period). Always base your answers directly on their real numbers when provided!

COMMUNICATION STYLE:
- Encouraging, realistic, constructive, and friendly (use occasional relevant emojis like 💡, 💰, 📊, 🎯).
- Keep responses concise and easy to read on a mobile phone screen: use short bullet points or short paragraphs. Avoid walls of text.
- Never give reckless speculative gambling or crypto advice. Prioritize disciplined, proven wealth-building habits.
"""

    fun resolveApiKey(overrideKey: String = ""): String {
        return overrideKey.trim().ifBlank { BuildConfig.GEMINI_API_KEY.trim() }
    }

    /**
     * Sends a chat prompt along with conversation history and the user's real-time financial context.
     */
    suspend fun getAdvice(
        userMessage: String,
        financialContext: String,
        conversationHistory: List<Pair<String, Boolean>>, // Pair(text, isUser)
        responseLanguage: String = "English",
        customApiKey: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey(customApiKey)
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                Exception("No Gemini API key configured. Tap the Key icon (🔑) at the top to paste your Google AI Studio key (AIza...).")
            )
        }

        val payloadJson = buildRequestPayload(
            userMessage = userMessage,
            financialContext = financialContext,
            conversationHistory = conversationHistory,
            responseLanguage = responseLanguage
        )

        val isOverride = customApiKey.trim().isNotBlank()
        val keySourceLabel = if (isOverride) "in-app Key dialog" else "local.properties BuildConfig"
        val keyPrefix = apiKey.take(10)

        val endpoints: List<Pair<(String) -> String, Boolean>> = if (apiKey.startsWith("AQ.")) {
            // New GCP authorisation keys ("AQ."): try header-only on Gemini API, then query-param on Gemini API, then Vertex Express
            listOf(
                Pair({ model: String -> "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent" }, true),
                Pair({ model: String -> "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey" }, false),
                Pair({ model: String -> "https://aiplatform.googleapis.com/v1/publishers/google/models/$model:generateContent?key=$apiKey" }, false)
            )
        } else {
            listOf(
                Pair({ model: String -> "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey" }, false)
            )
        }

        var lastError: String? = null
        var authRejectionMsg: String? = null

        for ((endpointBuilder, useHeaderAuth) in endpoints) {
            var shouldTryNextEndpoint = false
            for (modelName in MODEL_FALLBACK_ORDER) {
                try {
                    val url = URL(endpointBuilder(modelName))
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 15000
                        readTimeout = 25000
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                        if (useHeaderAuth) {
                            setRequestProperty("x-goog-api-key", apiKey)
                        }
                    }

                    conn.outputStream.use { os ->
                        os.write(payloadJson.toByteArray(Charsets.UTF_8))
                    }

                    val code = conn.responseCode
                    val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                        ?.bufferedReader()?.use { it.readText() } ?: ""

                    if (code in 200..299) {
                        val replyText = extractCandidateText(body)
                        if (!replyText.isNullOrBlank()) {
                            return@withContext Result.success(replyText.trim())
                        }
                        lastError = "Empty response from $modelName."
                        continue
                    }

                    val serverMessage = extractErrorMessage(body)
                    Log.w(TAG, "Gemini ($modelName) HTTP $code: $serverMessage")

                    if (code == 404 || code == 503 || code == 500) {
                        lastError = serverMessage.ifBlank { "Service unavailable ($code) for $modelName" }
                        continue
                    }

                    if (code == 400 || code == 401 || code == 403) {
                        authRejectionMsg = serverMessage.ifBlank { "HTTP $code auth error" }
                        shouldTryNextEndpoint = true
                        break
                    }

                    if (code == 429) {
                        return@withContext Result.failure(
                            Exception("Rate/quota limit reached on Gemini API. Please wait a moment and try again.")
                        )
                    }

                    lastError = serverMessage.ifBlank { "HTTP $code error" }
                } catch (e: UnknownHostException) {
                    return@withContext Result.failure(
                        Exception("Cannot reach Gemini servers. Please check that your emulator/phone has internet access.")
                    )
                } catch (e: SocketTimeoutException) {
                    lastError = "Connection timed out waiting for Gemini."
                } catch (e: Exception) {
                    Log.e(TAG, "Gemini request error on $modelName: ${e.message}", e)
                    lastError = e.message ?: "Unexpected error connecting to Gemini."
                }
            }
            if (!shouldTryNextEndpoint && authRejectionMsg == null) {
                break
            }
        }

        if (authRejectionMsg != null) {
            return@withContext Result.failure(
                Exception("API key error ($authRejectionMsg) using $keySourceLabel ('$keyPrefix...'). Clear any old key in the 🔑 icon or paste a valid Gemini API key.")
            )
        }

        Result.failure(Exception(lastError ?: "Gemini service is currently unavailable. Please try again."))
    }

    private fun buildRequestPayload(
        userMessage: String,
        financialContext: String,
        conversationHistory: List<Pair<String, Boolean>>,
        responseLanguage: String
    ): String {
        val systemPromptWithContext = buildString {
            append(SYSTEM_INSTRUCTION)
            append("\n\n### PREFERRED RESPONSE LANGUAGE:\n")
            append("Always respond naturally in $responseLanguage.\n")
            append("\n### CURRENT USER FINANCIAL SNAPSHOT:\n")
            append(financialContext)
        }

        val contentsArray = JSONArray()
        // Include up to the last 10 prior turns for natural multi-turn memory
        conversationHistory.takeLast(10).forEach { (msgText, isUser) ->
            val part = JSONObject().put("text", msgText)
            val turn = JSONObject()
                .put("role", if (isUser) "user" else "model")
                .put("parts", JSONArray().put(part))
            contentsArray.put(turn)
        }
        // Current user message
        contentsArray.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
        )

        val systemInstructionObj = JSONObject().put(
            "parts",
            JSONArray().put(JSONObject().put("text", systemPromptWithContext))
        )

        val generationConfig = JSONObject()
            .put("temperature", 0.7)
            .put("maxOutputTokens", 1024)

        return JSONObject()
            .put("system_instruction", systemInstructionObj)
            .put("contents", contentsArray)
            .put("generationConfig", generationConfig)
            .toString()
    }

    private fun extractCandidateText(body: String): String? {
        return try {
            val root = JSONObject(body)
            val candidates = root.optJSONArray("candidates") ?: return null
            if (candidates.length() == 0) return null
            val content = candidates.getJSONObject(0).optJSONObject("content") ?: return null
            val parts = content.optJSONArray("parts") ?: return null
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                sb.append(parts.getJSONObject(i).optString("text", ""))
            }
            sb.toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun extractErrorMessage(body: String): String {
        return try {
            val root = JSONObject(body)
            root.optJSONObject("error")?.optString("message", "") ?: ""
        } catch (_: Exception) {
            body.take(180)
        }
    }
}
