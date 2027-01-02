package com.example.pesatrack.data.repository

import com.example.pesatrack.data.local.dao.*
import com.example.pesatrack.data.local.entity.*
import com.example.pesatrack.data.preferences.UserPreferencesManager
import com.example.pesatrack.util.CurrencyExchangeHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
class FinanceRepository(
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val budgetPeriodDao: BudgetPeriodDao,
    private val financialGoalDao: FinancialGoalDao,
    private val recurringExpenseDao: RecurringExpenseDao,
    private val detectedTransactionDao: DetectedTransactionDao,
    val userPreferences: UserPreferencesManager
) {
    // Transactions
    fun getTransactionsByPeriod(periodId: Long): Flow<List<TransactionEntity>> =
        transactionDao.getTransactionsByPeriod(periodId)

    fun getTransactionsByDateRange(start: Long, end: Long): Flow<List<TransactionEntity>> =
        transactionDao.getTransactionsByDateRange(start, end)

    fun getRecentTransactions(limit: Int = 10): Flow<List<TransactionEntity>> =
        transactionDao.getRecentTransactions(limit)

    fun getTotalExpensesForPeriod(periodId: Long): Flow<Double?> =
        transactionDao.getTotalExpensesForPeriod(periodId)

    fun getTotalIncomeForPeriod(periodId: Long): Flow<Double?> =
        transactionDao.getTotalIncomeForPeriod(periodId)

    fun getTotalSavingsForPeriod(periodId: Long): Flow<Double?> =
        transactionDao.getTotalSavingsForPeriod(periodId)

    fun getSpentInCategory(categoryId: Long, periodId: Long): Flow<Double?> =
        transactionDao.getSpentInCategory(categoryId, periodId)

    suspend fun insertTransaction(transaction: TransactionEntity): Long =
        transactionDao.insert(transaction)

    suspend fun deleteTransaction(transaction: TransactionEntity) =
        transactionDao.delete(transaction)

    /** Converts an amount into the user's home currency using the cached FX rates (or the built-in defaults when offline). */
    suspend fun toHomeCurrency(amount: Double, currency: String): Double {
        val home = userPreferences.currencyCodeFlow.first()
        if (currency.equals(home, ignoreCase = true)) return amount
        val rates = CurrencyExchangeHelper.parseCachedRates(userPreferences.fxCacheFlow.first().first)
        return CurrencyExchangeHelper.convert(amount, currency.uppercase(), home, rates).convertedAmount
    }

    // Categories
    fun getAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategories()
    fun getCategoriesByType(type: String): Flow<List<CategoryEntity>> = categoryDao.getCategoriesByType(type)
    suspend fun getCategoryById(id: Long): CategoryEntity? = categoryDao.getById(id)
    suspend fun insertCategory(category: CategoryEntity): Long = categoryDao.insert(category)
    suspend fun updateCategory(category: CategoryEntity) = categoryDao.update(category)
    suspend fun deleteCategory(category: CategoryEntity) = categoryDao.delete(category)

    // Budget Periods
    fun getAllPeriods(): Flow<List<BudgetPeriodEntity>> = budgetPeriodDao.getAllPeriods()
    fun getActivePeriod(): Flow<BudgetPeriodEntity?> = budgetPeriodDao.getActivePeriod()
    suspend fun insertPeriod(period: BudgetPeriodEntity): Long {
        if (period.isActive) {
            budgetPeriodDao.deactivateAll()
        }
        return budgetPeriodDao.insert(period)
    }
    suspend fun updatePeriod(period: BudgetPeriodEntity) = budgetPeriodDao.update(period)
    suspend fun getPeriodById(id: Long): BudgetPeriodEntity? = budgetPeriodDao.getById(id)
    suspend fun getPeriodForDate(date: Long): BudgetPeriodEntity? = budgetPeriodDao.getPeriodForDate(date)
    
    suspend fun updateTransaction(transaction: TransactionEntity) = transactionDao.update(transaction)

    /**
    * Moves every other transaction with the same name, type and old category
    * (in every month) to [newCategoryId]. Returns how many moved.
    */
    suspend fun recategorizeSimilar(original: TransactionEntity, newCategoryId: Long): Int {
        val name = counterpartyOf(original.description)
        if (name.isBlank()) return 0
        val similar = transactionDao.getAllOnce().filter {
            it.id != original.id &&
                it.type == original.type &&
                it.categoryId == original.categoryId &&
                counterpartyOf(it.description).equals(name, ignoreCase = true)
        }
        similar.forEach { transactionDao.update(it.copy(categoryId = newCategoryId)) }
        return similar.size
    }

    /** "JAMII TELECOMMUNICATIONS LTD (254747900410-D500) (M-PESA)" -> "JAMII TELECOMMUNICATIONS LTD" */
    private fun counterpartyOf(description: String): String =
        description.substringBefore(" (").trim()

    /**
     * How the user has categorised each name, e.g. "EXPENSE|jamii telecommunications ltd" -> 7.
     * Built oldest-to-newest, so the most recent transaction with that name wins.
     */
    suspend fun learnedCategories(): Map<String, Long> =
        transactionDao.getAllOnce()
            .sortedBy { it.date }
            .associate { learnKey(it.type, it.description) to it.categoryId }

    /** The same key for a saved description and for a freshly parsed SMS counterparty. */
    fun learnKey(type: String, nameOrDescription: String): String =
        type + "|" + counterpartyOf(nameOrDescription).lowercase()

    /** Only one caller at a time may create a month's period, so October is never created twice. */
    private val periodLock = Mutex()

    /** 00:00 on the 1st of the month of [date], and the last millisecond of that month. */
    fun monthBounds(date: Long): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = date
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        return start to cal.timeInMillis - 1
    }

    /** The budget period this date falls in. If that month has no period yet, it is created (not active). */
    suspend fun periodForDate(date: Long): BudgetPeriodEntity = periodLock.withLock {
        budgetPeriodDao.getPeriodForDate(date)?.let { return@withLock it }
        val (start, end) = monthBounds(date)
        val period = BudgetPeriodEntity(
            name = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(date)),
            startDate = start,
            endDate = end,
            isActive = false
        )
        period.copy(id = budgetPeriodDao.insert(period))
    }

    /**
     * Safe to run every time the app opens: each period covers a whole month, and each transaction
     * sits in the month it really happened in. Returns how many transactions were moved.
     */
    suspend fun repairTransactionPeriods(): Int {
        budgetPeriodDao.getAllPeriodsOnce().forEach { p ->
            val (start, end) = monthBounds(p.startDate)
            if (p.startDate != start || p.endDate != end) {
                budgetPeriodDao.update(p.copy(startDate = start, endDate = end))
            }
        }
        var moved = 0
        transactionDao.getAllOnce().forEach { tx ->
            val right = periodForDate(tx.date)
            if (right.id != tx.periodId) {
                transactionDao.update(tx.copy(periodId = right.id))
                moved++
            }
        }
        return moved
    }

    /** Makes this month's period the active one (on 1 January, January takes over). Keeps last month's budget. */
    suspend fun activateCurrentMonth() {
        val current = periodForDate(System.currentTimeMillis())
        if (current.isActive) return
        val previous = budgetPeriodDao.getActivePeriod().first()
        budgetPeriodDao.deactivateAll()
        budgetPeriodDao.update(
            current.copy(
                isActive = true,
                totalIncome = if (current.totalIncome > 0) current.totalIncome else previous?.totalIncome ?: 0.0,
                savingsTarget = if (current.savingsTarget > 0) current.savingsTarget else previous?.savingsTarget ?: 0.0
            )
        )
    }

    // Financial Goals
    fun getGoalsByPeriod(periodId: Long): Flow<List<FinancialGoalEntity>> =
        financialGoalDao.getGoalsByPeriod(periodId)

    fun getActiveGoals(): Flow<List<FinancialGoalEntity>> = financialGoalDao.getActiveGoals()
    fun getAchievedGoals(): Flow<List<FinancialGoalEntity>> = financialGoalDao.getAchievedGoals()
    suspend fun insertGoal(goal: FinancialGoalEntity): Long = financialGoalDao.insert(goal)
    suspend fun updateGoal(goal: FinancialGoalEntity) = financialGoalDao.update(goal)
    suspend fun deleteGoal(goal: FinancialGoalEntity) = financialGoalDao.delete(goal)
    suspend fun markGoalAchieved(goalId: Long, isAchieved: Boolean) {
        val goal = financialGoalDao.getById(goalId) ?: return
        financialGoalDao.update(
            goal.copy(
                isAchieved = isAchieved,
                achievedAt = if (isAchieved) System.currentTimeMillis() else null
            )
        )
    }

    // Recurring Expenses (Rent, Electricity, Water, School Transport, etc.)
    fun getAllRecurringExpenses(): Flow<List<RecurringExpenseEntity>> =
        recurringExpenseDao.getAllRecurringExpenses()

    fun getActiveRecurringExpenses(): Flow<List<RecurringExpenseEntity>> =
        recurringExpenseDao.getActiveRecurringExpenses()

    suspend fun insertRecurringExpense(expense: RecurringExpenseEntity): Long =
        recurringExpenseDao.insert(expense)

    suspend fun updateRecurringExpense(expense: RecurringExpenseEntity) =
        recurringExpenseDao.update(expense)

    suspend fun deleteRecurringExpense(expense: RecurringExpenseEntity) =
        recurringExpenseDao.delete(expense)

    // Detected Transactions from Notifications/SMS
    fun getPendingDetectedTransactions(): Flow<List<DetectedTransactionEntity>> =
        detectedTransactionDao.getPendingTransactions()

    fun getPendingDetectedCount(): Flow<Int> =
        detectedTransactionDao.getPendingCount()

    fun getAllDetectedTransactions(): Flow<List<DetectedTransactionEntity>> =
        detectedTransactionDao.getAllDetectedTransactions()

    suspend fun insertDetectedTransaction(detected: DetectedTransactionEntity): Long =
        detectedTransactionDao.insert(detected)

    suspend fun markDetectedAsApproved(id: Long) =
        detectedTransactionDao.markAsApproved(id)

    suspend fun markDetectedAsDismissed(id: Long) =
        detectedTransactionDao.markAsDismissed(id)

    suspend fun clearDismissedDetected() =
        detectedTransactionDao.clearDismissed()

    suspend fun existsDetectedByReference(code: String): Boolean =
        detectedTransactionDao.existsByReference(code)

    suspend fun getDetectedByReference(code: String): DetectedTransactionEntity? =
        detectedTransactionDao.getByReferenceCode(code)
}

