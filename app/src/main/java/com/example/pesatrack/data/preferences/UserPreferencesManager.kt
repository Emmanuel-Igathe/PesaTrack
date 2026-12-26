package com.example.pesatrack.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "pesatrack_prefs")

data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val name: String,
    val country: String,
    val flag: String
)

object Currencies {
    val list = listOf(
        CurrencyInfo("KES", "KSh", "Kenyan Shilling", "Kenya", "🇰🇪"),
        CurrencyInfo("USD", "$", "US Dollar", "United States", "🇺🇸"),
        CurrencyInfo("UGX", "USh", "Ugandan Shilling", "Uganda", "🇺🇬"),
        CurrencyInfo("TZS", "TSh", "Tanzanian Shilling", "Tanzania", "🇹🇿"),
        CurrencyInfo("RWF", "RF", "Rwandan Franc", "Rwanda", "🇷🇼"),
        CurrencyInfo("NGN", "₦", "Nigerian Naira", "Nigeria", "🇳🇬"),
        CurrencyInfo("GHS", "GH₵", "Ghanaian Cedi", "Ghana", "🇬🇭"),
        CurrencyInfo("ZAR", "R", "South African Rand", "South Africa", "🇿🇦"),
        CurrencyInfo("GBP", "£", "British Pound", "United Kingdom", "🇬🇧"),
        CurrencyInfo("EUR", "€", "Euro", "European Union", "🇪🇺"),
        CurrencyInfo("CAD", "CA$", "Canadian Dollar", "Canada", "🇨🇦"),
        CurrencyInfo("INR", "₹", "Indian Rupee", "India", "🇮🇳"),
        CurrencyInfo("AUD", "AU$", "Australian Dollar", "Australia", "🇦🇺")
    )

    fun getByCode(code: String): CurrencyInfo {
        return list.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: list[0]
    }

    fun getByCountry(country: String): CurrencyInfo {
        return list.firstOrNull { it.country.equals(country, ignoreCase = true) } ?: list[0]
    }
}

data class UserProfile(
    val fullName: String,
    val phoneNumber: String,
    val email: String,
    val country: String,
    val isRegistered: Boolean,
    val isLoggedIn: Boolean
)

data class MmfSavingsPlan(
    val fundName: String = "Etica MMF",
    val contributionAmount: Double = 5000.0,
    val frequency: String = "MONTHLY", // WEEKLY, BIWEEKLY, MONTHLY, QUARTERLY
    val annualYieldPercent: Double = 17.0,
    val currentBalance: Double = 0.0,
    val applyWithholdingTax: Boolean = true,
    val isConfigured: Boolean = false
)

class UserPreferencesManager(private val context: Context) {

    companion object {
        val KEY_CURRENCY_CODE = stringPreferencesKey("currency_code")
        val KEY_USER_NAME = stringPreferencesKey("user_name")
        val KEY_PHONE_NUMBER = stringPreferencesKey("phone_number")
        val KEY_EMAIL = stringPreferencesKey("email")
        val KEY_COUNTRY = stringPreferencesKey("country")
        val KEY_PASSWORD_HASH = stringPreferencesKey("password_hash")
        val KEY_IS_REGISTERED = booleanPreferencesKey("is_registered")
        val KEY_IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val KEY_BUDGET_ALERTS_ENABLED = booleanPreferencesKey("budget_alerts_enabled")
        val KEY_GOAL_REMINDERS_ENABLED = booleanPreferencesKey("goal_reminders_enabled")
        val KEY_AUTO_RECORD_TRANSACTIONS = booleanPreferencesKey("auto_record_transactions")
        val KEY_NOTIFICATION_READER_ENABLED = booleanPreferencesKey("notification_reader_enabled")

        // FX Cache
        val KEY_FX_RATES_JSON = stringPreferencesKey("fx_rates_json")
        val KEY_FX_UPDATED_AT = longPreferencesKey("fx_updated_at")

        // MMF / Savings Growth Plan
        val KEY_MMF_FUND_NAME = stringPreferencesKey("mmf_fund_name")
        val KEY_MMF_CONTRIBUTION = doublePreferencesKey("mmf_contribution")
        val KEY_MMF_FREQUENCY = stringPreferencesKey("mmf_frequency")
        val KEY_MMF_YIELD = doublePreferencesKey("mmf_yield")
        val KEY_MMF_BALANCE = doublePreferencesKey("mmf_balance")
        val KEY_MMF_WHT = booleanPreferencesKey("mmf_wht")
        val KEY_MMF_CONFIGURED = booleanPreferencesKey("mmf_configured")

        // Language & Accessibility Voice Reader
        val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        val KEY_VOICE_READER_ENABLED = booleanPreferencesKey("voice_reader_enabled")
        val KEY_AUTO_READ_BOT_ENABLED = booleanPreferencesKey("auto_read_bot_enabled")
        val KEY_VOICE_SPEECH_RATE = floatPreferencesKey("voice_speech_rate")

        // PesaBot Chat History
        // (The old "gemini_api_key" preference is no longer used: PesaBot goes through Firebase AI Logic.)
        val KEY_LEGACY_GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val KEY_CHAT_SESSIONS_JSON = stringPreferencesKey("pesabot_chat_sessions_json")

        // Appearance (Theme Mode & Font)
        val KEY_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val KEY_FONT_CHOICE = stringPreferencesKey("app_font_choice")
    }

    val isRegisteredFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_IS_REGISTERED] ?: false
    }

    val isLoggedInFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_IS_LOGGED_IN] ?: false
    }

    val userProfileFlow: Flow<UserProfile> = context.dataStore.data.map { prefs ->
        UserProfile(
            fullName = prefs[KEY_USER_NAME] ?: "",
            phoneNumber = prefs[KEY_PHONE_NUMBER] ?: "",
            email = prefs[KEY_EMAIL] ?: "",
            country = prefs[KEY_COUNTRY] ?: "Kenya",
            isRegistered = prefs[KEY_IS_REGISTERED] ?: false,
            isLoggedIn = prefs[KEY_IS_LOGGED_IN] ?: false
        )
    }

    val storedPasswordHashFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_PASSWORD_HASH] ?: ""
    }

    val currencyCodeFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_CURRENCY_CODE] ?: "KES"
    }

    val userNameFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_USER_NAME] ?: "Student"
    }

    val budgetAlertsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_BUDGET_ALERTS_ENABLED] ?: true
    }

    val goalRemindersEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_GOAL_REMINDERS_ENABLED] ?: true
    }

    val autoRecordTransactionsFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_AUTO_RECORD_TRANSACTIONS] ?: false
    }

    val notificationReaderEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_NOTIFICATION_READER_ENABLED] ?: true
    }

    suspend fun registerUser(
        fullName: String,
        phoneNumber: String,
        email: String,
        country: String,
        currencyCode: String,
        passwordHash: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[KEY_USER_NAME] = fullName
            prefs[KEY_PHONE_NUMBER] = phoneNumber
            prefs[KEY_EMAIL] = email
            prefs[KEY_COUNTRY] = country
            prefs[KEY_CURRENCY_CODE] = currencyCode
            prefs[KEY_PASSWORD_HASH] = passwordHash
            prefs[KEY_IS_REGISTERED] = true
            prefs[KEY_IS_LOGGED_IN] = true
        }
    }

    suspend fun setLoggedIn(loggedIn: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_IS_LOGGED_IN] = loggedIn
        }
    }

    suspend fun setCurrency(currencyCode: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_CURRENCY_CODE] = currencyCode
        }
    }

    suspend fun setUserName(name: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_USER_NAME] = name
        }
    }
    
    /** Profile page: saves the editable personal details in one go. */
    suspend fun updateProfile(
        fullName: String,
        phoneNumber: String,
        country: String,
        currencyCode: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[KEY_USER_NAME] = fullName
            prefs[KEY_PHONE_NUMBER] = phoneNumber
            prefs[KEY_COUNTRY] = country
            prefs[KEY_CURRENCY_CODE] = currencyCode
        }
    }

    suspend fun setBudgetAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BUDGET_ALERTS_ENABLED] = enabled
        }
    }

    suspend fun setGoalRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_GOAL_REMINDERS_ENABLED] = enabled
        }
    }

    suspend fun updatePassword(newPasswordHash: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_PASSWORD_HASH] = newPasswordHash
            prefs[KEY_IS_LOGGED_IN] = true
        }
    }

    suspend fun setAutoRecordTransactions(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_AUTO_RECORD_TRANSACTIONS] = enabled
        }
    }

    suspend fun setNotificationReaderEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_NOTIFICATION_READER_ENABLED] = enabled
        }
    }

    val fxCacheFlow: Flow<Pair<String, Long>> = context.dataStore.data.map { prefs ->
        Pair(prefs[KEY_FX_RATES_JSON] ?: "", prefs[KEY_FX_UPDATED_AT] ?: 0L)
    }

    suspend fun saveFxCache(ratesJson: String, updatedAt: Long) {
        context.dataStore.edit { prefs ->
            prefs[KEY_FX_RATES_JSON] = ratesJson
            prefs[KEY_FX_UPDATED_AT] = updatedAt
        }
    }

    val mmfPlanFlow: Flow<MmfSavingsPlan> = context.dataStore.data.map { prefs ->
        MmfSavingsPlan(
            fundName = prefs[KEY_MMF_FUND_NAME] ?: "Etica MMF",
            contributionAmount = prefs[KEY_MMF_CONTRIBUTION] ?: 5000.0,
            frequency = prefs[KEY_MMF_FREQUENCY] ?: "MONTHLY",
            annualYieldPercent = prefs[KEY_MMF_YIELD] ?: 17.0,
            currentBalance = prefs[KEY_MMF_BALANCE] ?: 0.0,
            applyWithholdingTax = prefs[KEY_MMF_WHT] ?: true,
            isConfigured = prefs[KEY_MMF_CONFIGURED] ?: false
        )
    }

    suspend fun saveMmfPlan(plan: MmfSavingsPlan) {
        context.dataStore.edit { prefs ->
            prefs[KEY_MMF_FUND_NAME] = plan.fundName
            prefs[KEY_MMF_CONTRIBUTION] = plan.contributionAmount
            prefs[KEY_MMF_FREQUENCY] = plan.frequency
            prefs[KEY_MMF_YIELD] = plan.annualYieldPercent
            prefs[KEY_MMF_BALANCE] = plan.currentBalance
            prefs[KEY_MMF_WHT] = plan.applyWithholdingTax
            prefs[KEY_MMF_CONFIGURED] = true
        }
    }

    val appLanguageFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_APP_LANGUAGE] ?: "en"
    }

    val voiceReaderEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_VOICE_READER_ENABLED] ?: true
    }

    val autoReadBotEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_AUTO_READ_BOT_ENABLED] ?: false
    }

    val voiceSpeechRateFlow: Flow<Float> = context.dataStore.data.map { prefs ->
        prefs[KEY_VOICE_SPEECH_RATE] ?: 1.0f
    }

    suspend fun setAppLanguage(code: String) {
        context.dataStore.edit { prefs -> prefs[KEY_APP_LANGUAGE] = code }
    }

    suspend fun setVoiceReaderEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_VOICE_READER_ENABLED] = enabled }
    }

    suspend fun setAutoReadBotEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_AUTO_READ_BOT_ENABLED] = enabled }
    }

    suspend fun setVoiceSpeechRate(rate: Float) {
        context.dataStore.edit { prefs -> prefs[KEY_VOICE_SPEECH_RATE] = rate }
    }

    /** Deletes any Gemini key a user pasted in older versions of the app. */
    suspend fun clearLegacyGeminiApiKey() {
        context.dataStore.edit { prefs -> prefs.remove(KEY_LEGACY_GEMINI_API_KEY) }
    }

    val chatSessionsJsonFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_CHAT_SESSIONS_JSON] ?: ""
    }

    suspend fun saveChatSessionsJson(json: String) {
        context.dataStore.edit { prefs -> prefs[KEY_CHAT_SESSIONS_JSON] = json }
    }

    val themeModeFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_THEME_MODE] ?: "SYSTEM"
    }

    val fontChoiceFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_FONT_CHOICE] ?: "DEFAULT"
    }

    suspend fun setThemeMode(modeCode: String) {
        context.dataStore.edit { prefs -> prefs[KEY_THEME_MODE] = modeCode }
    }

    suspend fun setFontChoice(fontCode: String) {
        context.dataStore.edit { prefs -> prefs[KEY_FONT_CHOICE] = fontCode }
    }
}
