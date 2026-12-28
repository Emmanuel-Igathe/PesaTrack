package com.example.pesatrack.util

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ResponseStoppedException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.timeout
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Talks to Google Gemini for PesaBot through Firebase AI Logic.
 *
 * There is NO Gemini API key in the app: requests go through the Firebase project,
 * and App Check (set up in PesaTrackApp) makes sure only the genuine app can call it.
 */
object GeminiAdvisorService {

    private const val TAG = "GeminiAdvisorService"
    // Tried in order; if one is unavailable or retired, PesaBot falls back to the next.
    // Checked against this Firebase project on 15 Dec 2026.
    private val MODEL_FALLBACK_ORDER = listOf(
        "gemini-3.6-flash",      // newest, best answers
        "gemini-3.5-flash",      // previous generation, same quality class
        "gemini-3.5-flash-lite"  // lightest and cheapest, used if the others fail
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

    /**
     * Sends a chat prompt along with conversation history and the user's real-time financial context.
     */
    suspend fun getAdvice(
        userMessage: String,
        financialContext: String,
        conversationHistory: List<Pair<String, Boolean>>, // Pair(text, isUser)
        responseLanguage: String = "English"
    ): Result<String> = withContext(Dispatchers.IO) {
        val systemPrompt = buildSystemPrompt(financialContext, responseLanguage)

        // Up to the last 10 turns for multi-turn memory. Earlier error replies ("⚠️ ...") are skipped.
        val history = conversationHistory
            .filterNot { (text, isUser) -> !isUser && text.startsWith("⚠️") }
            .takeLast(10)
            .map { (text, isUser) ->
                content(role = if (isUser) "user" else "model") { text(text) }
            }

        var lastError: String? = null

        for (modelName in MODEL_FALLBACK_ORDER) {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = modelName,
                    
                    generationConfig = generationConfig {
                        temperature = 0.7f
                        maxOutputTokens = 1024
                        // Think Briefly before answering: Coaching replies dont need deep reasoning,and it much faster
                        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                    },
                    systemInstruction = content { text(systemPrompt) }
                )

                val reply = model.startChat(history).sendMessage(userMessage).text
                if (!reply.isNullOrBlank()) {
                    return@withContext Result.success(reply.trim())
                }
                lastError = "Empty response from $modelName."
            } catch (e: QuotaExceededException) {
                return@withContext Result.failure(
                    Exception("PesaBot is very busy right now (usage limit reached). Please try again in a minute.")
                )
            } catch (e: ServiceDisabledException) {
                Log.e(TAG, "Firebase AI Logic is not enabled for this project", e)
                return@withContext Result.failure(
                    Exception("PesaBot is not switched on yet. (Developer: enable Firebase AI Logic in the Firebase console.)")
                )
            } catch (e: Exception) {
                if (isNetworkProblem(e)) {
                    return@withContext Result.failure(
                        Exception("Cannot reach PesaBot. Please check that your phone has internet access.")
                    )
                }
                // Other errors (e.g. model retired): try the next model
                Log.w(TAG, "Gemini ($modelName) failed: ${e.message}", e)
                lastError = e.message
            }
        }

        Result.failure(Exception(lastError ?: "PesaBot is currently unavailable. Please try again."))
    }
    
    
    /**
     * Streams PesaBot's reply piece by piece, so the user starts reading after a few seconds.
     * When Google is busy it waits 1s, then 2s, and retries the same model; after that it tries the next model.
     * A model that sends no new words for 30 seconds is treated as stuck, and the next model is tried.
     */
    @OptIn(FlowPreview::class)
    fun streamAdvice(
        userMessage: String,
        financialContext: String,
        conversationHistory: List<Pair<String, Boolean>>,
        responseLanguage: String = "English"
    ): Flow<String> = flow {
        val systemPrompt = buildSystemPrompt(financialContext, responseLanguage)
        val history = conversationHistory
            .filterNot { (text, isUser) -> !isUser && text.startsWith("⚠️") }
            .takeLast(10)
            .map { (text, isUser) -> content(role = if (isUser) "user" else "model") { text(text) } }

        var lastError: String? = null
        for (modelName in MODEL_FALLBACK_ORDER) {
            for (attempt in 0 until 3) {
                var emittedAny = false
                try {
                    val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                        modelName = modelName,
                        generationConfig = generationConfig {
                            temperature = 0.7f
                            maxOutputTokens = 2048
                            thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                        },
                        systemInstruction = content { text(systemPrompt) }
                    )
                    model.startChat(history).sendMessageStream(userMessage)
                        .timeout(30.seconds)              // no new words for 30s: this model is stuck
                        .collect { chunk ->
                            chunk.text?.let { piece ->
                                emittedAny = true
                                emit(piece)
                            }
                        }
                    if (emittedAny) return@flow          // finished: the whole reply was sent
                    lastError = "Empty response from $modelName."
                    break                                 // empty reply: try the next model
                } catch (e: TimeoutCancellationException) {
                    // Must come BEFORE CancellationException: a timeout is a special kind of cancellation
                    if (emittedAny) throw Exception("The reply was cut off. Please ask again.")
                    Log.w(TAG, "Gemini ($modelName) stalled: no words for 30 seconds")
                    lastError = "PesaBot is taking too long right now. Please try again in a moment."
                    break  
                                     } catch (e: ResponseStoppedException) {
                    // Google ended the reply early (usually the length limit): keep what already arrived
                    if (emittedAny) {
                        emit("\n\n_(PesaBot reached its reply length limit. Ask \"continue\" for the rest.)_")
                        return@flow
                    }
                    lastError = "PesaBot couldn't answer that one. Please try asking in a different way."
                    break                              // try the next model
                } catch (e: CancellationException) {
                    throw e                               // user left the screen: stop quietly
                } catch (e: QuotaExceededException) {
                    // Each model has its OWN free limit, so the next one may still work
                    lastError = "PesaBot is very busy right now (usage limit reached). Please try again in a minute."
                    break
                } catch (e: ServiceDisabledException) {
                    Log.e(TAG, "Firebase AI Logic is not enabled for this project", e)
                    throw Exception("PesaBot is not switched on yet. (Developer: enable Firebase AI Logic in the Firebase console.)")
                } catch (e: Exception) {
                    if (emittedAny) throw Exception("The reply was cut off. Please ask again.")
                    if (isNetworkProblem(e)) throw Exception("Cannot reach PesaBot. Please check that your phone has internet access.")
                    // Never show Google's raw English error text to the user
                    lastError = if (e is ServerException) "PesaBot is busy right now. Please try again in a moment." else e.message
                    if (e is ServerException && attempt < 2) {
                        delay(1000L shl attempt)          // Google is busy: wait 1s, then 2s, and retry
                        continue
                    }
                    Log.w(TAG, "Gemini ($modelName) failed: ${e.message}", e)
                    break                                 // try the next model
                }
            }
        }
        throw Exception(lastError ?: "PesaBot is currently unavailable. Please try again.")
    }.flowOn(Dispatchers.IO)

    private fun buildSystemPrompt(financialContext: String, responseLanguage: String): String =
        buildString {
            append(SYSTEM_INSTRUCTION)
            append("\n\n### PREFERRED RESPONSE LANGUAGE:\n")
            append("Always respond naturally in $responseLanguage.\n")
                        append("Keep replies short and practical: under 250 words unless the user asks for more detail.\n")
            append("\n### CURRENT USER FINANCIAL SNAPSHOT:\n")
            append(financialContext)
        }

    private fun isNetworkProblem(e: Throwable): Boolean {
        var cause: Throwable? = e
        while (cause != null) {
            if (cause is IOException) return true
            cause = cause.cause
        }
        return false
    }
}
