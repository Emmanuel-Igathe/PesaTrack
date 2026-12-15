package com.example.pesatrack.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.pesatrack.data.local.entity.*
import com.example.pesatrack.data.preferences.Currencies
import com.example.pesatrack.data.preferences.CurrencyInfo
import com.example.pesatrack.data.preferences.MmfSavingsPlan
import com.example.pesatrack.data.repository.FinanceRepository
import com.example.pesatrack.ui.theme.AppFontChoice
import com.example.pesatrack.ui.theme.AppThemeMode
import com.example.pesatrack.util.AppLanguage
import com.example.pesatrack.util.AppLanguages
import com.example.pesatrack.util.BudgetNotificationHelper
import com.example.pesatrack.util.CurrencyExchangeHelper
import com.example.pesatrack.util.ReportExporter
import com.example.pesatrack.util.FirebaseAuthHelper
import com.example.pesatrack.util.SecurityUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

data class BudgetAlertState(
    val hasAlert: Boolean = false,
    val isExceeded: Boolean = false,
    val spentPercentage: Int = 0,
    val message: String = ""
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: FinanceRepository,
    private val appContext: Context
) : ViewModel() {

    class Factory(
        private val repository: FinanceRepository,
        private val appContext: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
                return MainViewModel(repository, appContext) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
        // Login brute-force protection (in-memory, resets when the app process restarts)
    private var failedLoginAttempts = 0
    private var lockoutUntilMillis = 0L

    // User preferences & Authentication
    val userProfile: StateFlow<com.example.pesatrack.data.preferences.UserProfile> = repository.userPreferences.userProfileFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            com.example.pesatrack.data.preferences.UserProfile("", "", "", "Kenya", false, false)
        )

    val isRegistered: StateFlow<Boolean> = repository.userPreferences.isRegisteredFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isLoggedIn: StateFlow<Boolean> = repository.userPreferences.isLoggedInFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val currencyCode: StateFlow<String> = repository.userPreferences.currencyCodeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "KES")

    val userName: StateFlow<String> = repository.userPreferences.userNameFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Student")

    val budgetAlertsEnabled: StateFlow<Boolean> = repository.userPreferences.budgetAlertsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val currentCurrencyInfo: StateFlow<CurrencyInfo> = currencyCode.map { code ->
        Currencies.getByCode(code)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Currencies.list[0])

    val autoRecordEnabled: StateFlow<Boolean> = repository.userPreferences.autoRecordTransactionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val notificationReaderEnabled: StateFlow<Boolean> = repository.userPreferences.notificationReaderEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val pendingDetectedTransactions: StateFlow<List<DetectedTransactionEntity>> = repository.getPendingDetectedTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingDetectedCount: StateFlow<Int> = repository.getPendingDetectedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // FX Converter State (cached + live)
    val fxRates: StateFlow<Map<String, Double>> = repository.userPreferences.fxCacheFlow
        .map { (rawJson, _) -> CurrencyExchangeHelper.parseCachedRates(rawJson) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CurrencyExchangeHelper.defaultUsdRates)

    val fxUpdatedAt: StateFlow<Long> = repository.userPreferences.fxCacheFlow
        .map { (_, updatedAt) -> updatedAt }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    private val _fxIsRefreshing = MutableStateFlow(false)
    val fxIsRefreshing: StateFlow<Boolean> = _fxIsRefreshing.asStateFlow()

    private val _fxStatusMessage = MutableStateFlow<String?>(null)
    val fxStatusMessage: StateFlow<String?> = _fxStatusMessage.asStateFlow()

    fun refreshFxRates() {
        viewModelScope.launch {
            _fxIsRefreshing.value = true
            _fxStatusMessage.value = null
            val result = CurrencyExchangeHelper.fetchLiveRates()
            _fxIsRefreshing.value = false
            if (result.isSuccess) {
                val (_, compactJson) = result.getOrThrow()
                repository.userPreferences.saveFxCache(compactJson, System.currentTimeMillis())
                _fxStatusMessage.value = "Live FX rates updated"
            } else {
                _fxStatusMessage.value = "Offline mode: using saved rates"
            }
        }
    }

    // MMF & Savings Growth Plan
    val mmfPlan: StateFlow<MmfSavingsPlan> = repository.userPreferences.mmfPlanFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MmfSavingsPlan())

    fun saveMmfPlan(plan: MmfSavingsPlan) {
        viewModelScope.launch {
            repository.userPreferences.saveMmfPlan(plan)
        }
    }

    // Language & Voice Reader Accessibility
    private val voiceReader
        get() = (appContext.applicationContext as? com.example.pesatrack.PesaTrackApp)?.voiceReader
            ?: com.example.pesatrack.PesaTrackApp.instance.voiceReader

    val appLanguageCode: StateFlow<String> = repository.userPreferences.appLanguageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "en")

    val appLanguage: StateFlow<AppLanguage> = appLanguageCode
        .map { AppLanguages.getByCode(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppLanguages.list[0])

    val voiceReaderEnabled: StateFlow<Boolean> = repository.userPreferences.voiceReaderEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val autoReadBotEnabled: StateFlow<Boolean> = repository.userPreferences.autoReadBotEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val voiceSpeechRate: StateFlow<Float> = repository.userPreferences.voiceSpeechRateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val isVoiceSpeaking: StateFlow<Boolean> = voiceReader.isSpeaking
    val voiceWarning: StateFlow<String?> = voiceReader.languageStatusWarning

    fun setAppLanguage(code: String) {
        viewModelScope.launch {
            repository.userPreferences.setAppLanguage(code)
            voiceReader.stop()
        }
    }

    fun setVoiceReaderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.userPreferences.setVoiceReaderEnabled(enabled)
            if (!enabled) voiceReader.stop()
        }
    }

    fun setAutoReadBotEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.userPreferences.setAutoReadBotEnabled(enabled)
        }
    }

    fun setVoiceSpeechRate(rate: Float) {
        viewModelScope.launch {
            repository.userPreferences.setVoiceSpeechRate(rate)
        }
    }

    fun speakText(text: String) {
        if (!voiceReaderEnabled.value) return
        voiceReader.speak(text, appLanguageCode.value, voiceSpeechRate.value)
    }

    fun stopSpeaking() {
        voiceReader.stop()
    }

    fun openTtsInstallSettings(context: Context) {
        voiceReader.openTtsSettings(context)
    }

    override fun onCleared() {
        super.onCleared()
        voiceReader.stop()
    }

    // Appearance: Theme Mode & Font Choice
    val themeMode: StateFlow<AppThemeMode> = repository.userPreferences.themeModeFlow
        .map { AppThemeMode.fromCode(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeMode.SYSTEM)

    val fontChoice: StateFlow<AppFontChoice> = repository.userPreferences.fontChoiceFlow
        .map { AppFontChoice.fromCode(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppFontChoice.DEFAULT)

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.userPreferences.setThemeMode(mode.code)
        }
    }

    fun setFontChoice(font: AppFontChoice) {
        viewModelScope.launch {
            repository.userPreferences.setFontChoice(font.code)
        }
    }

       fun register(
        fullName: String,
        phoneNumber: String,
        email: String,
        country: String,
        password: String
    ) {
        viewModelScope.launch {
            val currency = Currencies.getByCountry(country)
            val hash = withContext(Dispatchers.Default) { SecurityUtil.hashPassword(password) }
            repository.userPreferences.registerUser(
                fullName = fullName,
                phoneNumber = phoneNumber,
                email = email,
                country = country,
                currencyCode = currency.code,
                passwordHash = hash
            )
        }
    }

        suspend fun login(identifier: String, inputPassword: String): Boolean {
        val now = System.currentTimeMillis()
        if (now < lockoutUntilMillis) return false

        val profile = userProfile.value
        val trimmedIdentifier = identifier.trim()
        if (trimmedIdentifier.isNotBlank()) {
            val matchesName = trimmedIdentifier.equals(profile.fullName.trim(), ignoreCase = true)
            val matchesEmail = trimmedIdentifier.equals(profile.email.trim(), ignoreCase = true)
            val matchesPhone = trimmedIdentifier == profile.phoneNumber.trim()
            val matchesEmailUser = profile.email.contains("@") &&
                    trimmedIdentifier.equals(profile.email.substringBefore("@").trim(), ignoreCase = true)
            val profileEmpty = profile.fullName.isBlank() && profile.email.isBlank()

            if (!matchesName && !matchesEmail && !matchesPhone && !matchesEmailUser && !profileEmpty) {
                registerFailedLogin(now)
                return false
            }
        }

                val storedHash = repository.userPreferences.storedPasswordHashFlow.first()
        var isValid = withContext(Dispatchers.Default) {
            SecurityUtil.verifyPassword(inputPassword, storedHash)
        }
        // True when the stored hash must be replaced (old format, or the password was reset)
        var mustSaveNewHash = isValid && SecurityUtil.isLegacyHash(storedHash)

        if (!isValid && profile.email.contains("@")) {
            // The password may have been reset through Firebase's email link.
            // Only Firebase knows the new password, so ask it (needs internet).
            if (FirebaseAuthHelper.checkPassword(profile.email.trim(), inputPassword)) {
                isValid = true
                mustSaveNewHash = true
            }
        }

        if (isValid) {
            failedLoginAttempts = 0
            lockoutUntilMillis = 0L
            if (mustSaveNewHash) {
                // Store the password on the phone as salted PBKDF2 so the next login works offline
                val newHash = withContext(Dispatchers.Default) { SecurityUtil.hashPassword(inputPassword) }
                repository.userPreferences.updatePassword(newHash)
            }
            repository.userPreferences.setLoggedIn(true)

        } else {
            registerFailedLogin(now)
        }
        return isValid
    }

    /** After 5 failures: lock for 30s, then 60s, 120s ... up to 15 minutes. */
    private fun registerFailedLogin(now: Long) {
        failedLoginAttempts++
        if (failedLoginAttempts >= 5) {
            val backoff = (30_000L shl (failedLoginAttempts - 5).coerceAtMost(5))
                .coerceAtMost(15 * 60_000L)
            lockoutUntilMillis = now + backoff
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.userPreferences.setLoggedIn(false)
        }
    }

    // Active Period
    val activePeriod: StateFlow<BudgetPeriodEntity?> = repository.getActivePeriod()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allPeriods: StateFlow<List<BudgetPeriodEntity>> = repository.getAllPeriods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Categories
    val categories: StateFlow<List<CategoryEntity>> = repository.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Goals
    val activeGoals: StateFlow<List<FinancialGoalEntity>> = repository.getActiveGoals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val achievedGoals: StateFlow<List<FinancialGoalEntity>> = repository.getAchievedGoals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Recurring expenses (rent, electricity, water, transport)
    val recurringExpenses: StateFlow<List<RecurringExpenseEntity>> = repository.getAllRecurringExpenses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Transactions for active period
    val activePeriodTransactions: StateFlow<List<TransactionEntity>> = activePeriod.flatMapLatest { period ->
        if (period != null) {
            repository.getTransactionsByPeriod(period.id)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Summary Totals
    val totalExpenses: StateFlow<Double> = activePeriodTransactions.map { txList ->
        txList.filter { it.type == "EXPENSE" }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalIncome: StateFlow<Double> = activePeriodTransactions.map { txList ->
        txList.filter { it.type == "INCOME" }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalSavings: StateFlow<Double> = activePeriodTransactions.map { txList ->
        txList.filter { it.type == "SAVINGS" }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Smart Budget Alert Computation (80% and 100%+ thresholds)
    val budgetAlertState: StateFlow<BudgetAlertState> = combine(
        activePeriod,
        totalExpenses,
        budgetAlertsEnabled
    ) { period, spent, alertsEnabled ->
        if (period == null || period.totalIncome <= 0 || !alertsEnabled) {
            BudgetAlertState()
        } else {
            val budget = period.totalIncome
            val percentage = ((spent / budget) * 100).toInt()
            when {
                spent >= budget -> {
                    BudgetAlertState(
                        hasAlert = true,
                        isExceeded = true,
                        spentPercentage = percentage,
                        message = "Budget Exceeded! You have spent ${percentage}% of your budget."
                    )
                }
                percentage >= 80 -> {
                    BudgetAlertState(
                        hasAlert = true,
                        isExceeded = false,
                        spentPercentage = percentage,
                        message = "Warning: You have reached ${percentage}% of your period budget!"
                    )
                }
                else -> BudgetAlertState()
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BudgetAlertState())

    init {
        // Create an initial active budget period if none exists
        viewModelScope.launch {
            repository.getActivePeriod().firstOrNull().let { existing ->
                if (existing == null) {
                    val cal = Calendar.getInstance()
                    val start = cal.apply { set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
                    val end = cal.apply {
                        set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                    }.timeInMillis
                    val monthName = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())

                    repository.insertPeriod(
                        BudgetPeriodEntity(
                            name = monthName,
                            startDate = start,
                            endDate = end,
                            totalIncome = 0.0,
                            savingsTarget = 0.0,
                            isActive = true
                        )
                    )
                }
            }
        }
    }

    fun setCurrency(code: String) {
        viewModelScope.launch {
            repository.userPreferences.setCurrency(code)
        }
    }

    fun setUserName(name: String) {
        viewModelScope.launch {
            repository.userPreferences.setUserName(name)
        }
    }

    fun setBudgetAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.userPreferences.setBudgetAlertsEnabled(enabled)
        }
    }

    fun setGoalRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.userPreferences.setGoalRemindersEnabled(enabled)
        }
    }

    fun createBudgetPeriod(name: String, income: Double, savingsTarget: Double, start: Long, end: Long) {
        viewModelScope.launch {
            val id = repository.insertPeriod(
                BudgetPeriodEntity(
                    name = name,
                    startDate = start,
                    endDate = end,
                    totalIncome = income,
                    savingsTarget = savingsTarget,
                    isActive = true
                )
            )

            // If user specified an initial income/pocket money, log it as an initial income transaction
            if (income > 0) {
                val incomeCategory = repository.getCategoriesByType("INCOME").first().firstOrNull()
                val catId = incomeCategory?.id ?: 1L
                repository.insertTransaction(
                    TransactionEntity(
                        amount = income,
                        type = "INCOME",
                        categoryId = catId,
                        description = "Pocket Money / Starting Balance",
                        date = System.currentTimeMillis(),
                        periodId = id
                    )
                )
            }
        }
    }

    fun updateActivePeriodBudget(income: Double, savingsTarget: Double) {
        val current = activePeriod.value ?: return
        viewModelScope.launch {
            repository.updatePeriod(
                current.copy(
                    totalIncome = income,
                    savingsTarget = savingsTarget
                )
            )
        }
    }

    fun addTransaction(
        amount: Double,
        type: String,
        categoryId: Long,
        description: String,
        date: Long = System.currentTimeMillis(),
        originalAmount: Double? = null,
        originalCurrency: String? = null
    ) {
        val active = activePeriod.value ?: return
        viewModelScope.launch {
            val period = repository.getPeriodForDate(date) ?: active
            repository.insertTransaction(
                TransactionEntity(
                    amount = amount,
                    type = type,
                    categoryId = categoryId,
                    description = description,
                    date = date,
                    periodId = period.id,
                    originalAmount = originalAmount,
                    originalCurrency = originalCurrency
                )
            )

            // Check if this new expense triggers the 80% or 100% threshold
            if (period.id == active.id && type == "EXPENSE" && period.totalIncome > 0 && budgetAlertsEnabled.value) {
                val currentSpent = totalExpenses.value + amount
                val percentage = ((currentSpent / period.totalIncome) * 100).toInt()
                val currSymbol = currentCurrencyInfo.value.symbol

                if (currentSpent >= period.totalIncome) {
                    BudgetNotificationHelper.sendBudgetAlert(
                        appContext,
                        "Budget Exceeded!",
                        "You have exceeded your period budget! Total spent: $currSymbol $currentSpent / $currSymbol ${period.totalIncome}"
                    )
                } else if (percentage >= 80) {
                    BudgetNotificationHelper.sendBudgetAlert(
                        appContext,
                        "Budget Warning ($percentage%)",
                        "You've spent $percentage% of your budget. $currSymbol ${period.totalIncome - currentSpent} remaining."
                    )
                }
            }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(tx)
        }
    }

    fun addGoal(
        title: String,
        targetAmount: Double,
        savedAmount: Double,
        goalType: String,
        deadline: Long?
    ) {
        val periodId = activePeriod.value?.id ?: 1L
        viewModelScope.launch {
            repository.insertGoal(
                FinancialGoalEntity(
                    title = title,
                    targetAmount = targetAmount,
                    savedAmount = savedAmount,
                    goalType = goalType,
                    deadline = deadline,
                    periodId = periodId,
                    isAchieved = savedAmount >= targetAmount && targetAmount > 0
                )
            )
        }
    }

    fun toggleGoalAchieved(goalId: Long, isAchieved: Boolean) {
        viewModelScope.launch {
            repository.markGoalAchieved(goalId, isAchieved)
        }
    }

    fun updateGoalProgress(goal: FinancialGoalEntity, newSavedAmount: Double) {
        viewModelScope.launch {
            val achieved = newSavedAmount >= goal.targetAmount
            repository.updateGoal(
                goal.copy(
                    savedAmount = newSavedAmount,
                    isAchieved = achieved,
                    achievedAt = if (achieved) System.currentTimeMillis() else null
                )
            )
        }
    }

    fun deleteGoal(goal: FinancialGoalEntity) {
        viewModelScope.launch {
            repository.deleteGoal(goal)
        }
    }

    // Custom Categories Management
    fun addCategory(
        name: String,
        type: String,
        icon: String = "category",
        colorHex: String = "#10B981",
        monthlyBudget: Double = 0.0,
        onCreated: ((CategoryEntity) -> Unit)? = null
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val existing = categories.value.firstOrNull {
                it.name.equals(cleanName, ignoreCase = true) && it.type.equals(type, ignoreCase = true)
            }
            if (existing != null) {
                onCreated?.invoke(existing)
                return@launch
            }
            val newEntity = CategoryEntity(
                name = cleanName,
                icon = icon,
                colorHex = colorHex,
                type = type,
                isCustom = true,
                monthlyBudget = monthlyBudget.coerceAtLeast(0.0)
            )
            val newId = repository.insertCategory(newEntity)
            onCreated?.invoke(newEntity.copy(id = newId))
        }
    }

    fun updateCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.updateCategory(category.copy(name = category.name.trim()))
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        if (!category.isCustom) return
        viewModelScope.launch {
            repository.deleteCategory(category)
        }
    }

    fun addRecurringExpense(name: String, amount: Double, categoryId: Long, dayOfMonth: Int) {
        viewModelScope.launch {
            repository.insertRecurringExpense(
                RecurringExpenseEntity(
                    name = name,
                    amount = amount,
                    categoryId = categoryId,
                    dayOfMonth = dayOfMonth,
                    isActive = true
                )
            )
        }
    }

    fun deleteRecurringExpense(expense: RecurringExpenseEntity) {
        viewModelScope.launch {
            repository.deleteRecurringExpense(expense)
        }
    }

    // Apply recurring expenses (e.g. rent, electricity, water) to the current period with one tap!
    fun applyRecurringExpensesToCurrentPeriod() {
        val period = activePeriod.value ?: return
        viewModelScope.launch {
            val recurringList = recurringExpenses.value.filter { it.isActive }
            recurringList.forEach { rec ->
                repository.insertTransaction(
                    TransactionEntity(
                        amount = rec.amount,
                        type = "EXPENSE",
                        categoryId = rec.categoryId,
                        description = "[Recurring] ${rec.name}",
                        date = System.currentTimeMillis(),
                        periodId = period.id,
                        isRecurring = true
                    )
                )
            }
        }
    }

    fun shareReport(context: Context) {
        val period = activePeriod.value
        val txs = activePeriodTransactions.value
        val catMap = categories.value.associateBy { it.id }
        val goals = activeGoals.value + achievedGoals.value

        val reportText = ReportExporter.generateReportText(
            currencySymbol = currentCurrencyInfo.value.symbol,
            period = period,
            transactions = txs,
            categories = catMap,
            goals = goals
        )

        ReportExporter.shareReport(
            context = context,
            reportContent = reportText,
            periodName = period?.name ?: "Monthly_Report"
        )
    }

    // Message Reader Settings & Review Actions
    fun setAutoRecordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.userPreferences.setAutoRecordTransactions(enabled)
        }
    }

    fun setNotificationReaderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.userPreferences.setNotificationReaderEnabled(enabled)
        }
    }

    fun approveDetectedTransaction(
        detected: DetectedTransactionEntity,
        overrideCategoryId: Long? = null,
        overrideAmount: Double? = null,
        overrideDescription: String? = null
    ) {
        val period = activePeriod.value ?: return
        viewModelScope.launch {
            val finalAmount = overrideAmount ?: repository.toHomeCurrency(detected.amount, detected.currency)
            val finalDesc = overrideDescription ?: "${detected.counterparty} (${detected.sender})"

            val targetCategory = if (overrideCategoryId != null) {
                categories.value.firstOrNull { it.id == overrideCategoryId }
            } else {
                categories.value.firstOrNull { it.name.equals(detected.suggestedCategoryName, ignoreCase = true) }
                    ?: categories.value.firstOrNull { if (detected.type == "INCOME") it.type == "INCOME" else it.type == "EXPENSE" }
            }
            val catId = targetCategory?.id ?: 1L

            addTransaction(
                amount = finalAmount,
                type = detected.type,
                categoryId = catId,
                description = finalDesc,
                date = detected.timestamp,
                originalAmount = detected.amount,
                originalCurrency = detected.currency
            )

            repository.markDetectedAsApproved(detected.id)
        }
    }

    fun approveAllPendingTransactions() {
        val period = activePeriod.value ?: return
        viewModelScope.launch {
            val pending = pendingDetectedTransactions.value
            pending.forEach { detected ->
                val targetCategory = categories.value.firstOrNull {
                    it.name.equals(detected.suggestedCategoryName, ignoreCase = true)
                } ?: categories.value.firstOrNull {
                    if (detected.type == "INCOME") it.type == "INCOME" else it.type == "EXPENSE"
                }
                val catId = targetCategory?.id ?: 1L

                repository.insertTransaction(
                    TransactionEntity(
                        amount = repository.toHomeCurrency(detected.amount, detected.currency),
                        type = detected.type,
                        categoryId = catId,
                        description = "${detected.counterparty} (${detected.sender})",
                        date = detected.timestamp,
                        periodId = period.id,
                        originalAmount = detected.amount,
                        originalCurrency = detected.currency
                    )
                )
                repository.markDetectedAsApproved(detected.id)
            }
        }
    }

    fun dismissDetectedTransaction(detected: DetectedTransactionEntity) {
        viewModelScope.launch {
            repository.markDetectedAsDismissed(detected.id)
        }
    }

    var isScanningSms = MutableStateFlow(false)
        private set

    fun scanAndImportDeviceMessages(
        context: Context,
        onResult: (scanned: Int, imported: Int) -> Unit
    ) {
        viewModelScope.launch {
            isScanningSms.value = true
            try {
                val scanResult = com.example.pesatrack.util.SmsInboxScanner.scanInbox(context)
                var importedCount = 0
                val autoRecord = autoRecordEnabled.value

                for (parsed in scanResult.transactions) {
                    val refCode = com.example.pesatrack.util.TransactionParser.dedupKey(parsed)

                    // Deduplicate
                    if (!repository.existsDetectedByReference(refCode)) {
                        val txPeriod = repository.getPeriodForDate(parsed.timestamp)
                        val targetCategory = categories.value.firstOrNull {
                            it.name.equals(parsed.suggestedCategory, ignoreCase = true)
                        } ?: categories.value.firstOrNull {
                            if (parsed.type == "INCOME") it.type == "INCOME" else it.type == "EXPENSE"
                        }
                        val catId = targetCategory?.id ?: 1L

                        if (autoRecord && txPeriod != null) {
                            // Directly record to transactions
                            repository.insertTransaction(
                                TransactionEntity(
                                    amount = repository.toHomeCurrency(parsed.amount, parsed.currency),
                                    type = parsed.type,
                                    categoryId = catId,
                                    description = "${parsed.counterparty} (${parsed.senderName})",
                                    date = parsed.timestamp,
                                    periodId = txPeriod.id,
                                    originalAmount = parsed.amount,
                                    originalCurrency = parsed.currency
                                )
                            )
                            repository.insertDetectedTransaction(
                                DetectedTransactionEntity(
                                    referenceCode = refCode,
                                    sender = parsed.senderName,
                                    rawMessage = parsed.rawMessage,
                                    amount = parsed.amount,
                                    currency = parsed.currency,
                                    type = parsed.type,
                                    suggestedCategoryName = targetCategory?.name ?: parsed.suggestedCategory,
                                    counterparty = parsed.counterparty,
                                    timestamp = parsed.timestamp,
                                    status = DetectedTransactionEntity.STATUS_APPROVED
                                )
                            )
                        } else {
                            // Queue for user review
                            repository.insertDetectedTransaction(
                                DetectedTransactionEntity(
                                    referenceCode = refCode,
                                    sender = parsed.senderName,
                                    rawMessage = parsed.rawMessage,
                                    amount = parsed.amount,
                                    currency = parsed.currency,
                                    type = parsed.type,
                                    suggestedCategoryName = targetCategory?.name ?: parsed.suggestedCategory,
                                    counterparty = parsed.counterparty,
                                    timestamp = parsed.timestamp,
                                    status = DetectedTransactionEntity.STATUS_PENDING
                                )
                            )
                        }
                        importedCount++
                    }
                }
                onResult(scanResult.totalScanned, importedCount)
            } catch (e: Exception) {
                onResult(0, 0)
            } finally {
                isScanningSms.value = false
            }
        }
    }

    fun parseAndProcessMessage(rawText: String): Boolean {
        val parsed = com.example.pesatrack.util.TransactionParser.parse(rawText) ?: return false
        viewModelScope.launch {
            val refCode = parsed.referenceCode ?: "MANUAL_${(parsed.senderName + "_" + parsed.amount + "_" + System.currentTimeMillis()).hashCode()}"
            repository.insertDetectedTransaction(
                DetectedTransactionEntity(
                    referenceCode = refCode,
                    sender = parsed.senderName,
                    rawMessage = parsed.rawMessage,
                    amount = parsed.amount,
                    currency = parsed.currency,
                    type = parsed.type,
                    suggestedCategoryName = parsed.suggestedCategory,
                    counterparty = parsed.counterparty,
                    timestamp = parsed.timestamp,
                    status = DetectedTransactionEntity.STATUS_PENDING
                )
            )
        }
        return true
    }
}
