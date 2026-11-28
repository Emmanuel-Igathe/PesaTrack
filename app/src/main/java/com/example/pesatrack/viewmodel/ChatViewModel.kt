package com.example.pesatrack.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pesatrack.data.local.entity.BudgetPeriodEntity
import com.example.pesatrack.data.local.entity.CategoryEntity
import com.example.pesatrack.data.local.entity.GoalEntity
import com.example.pesatrack.data.local.entity.TransactionEntity
import com.example.pesatrack.data.repository.PesaTrackRepository
import com.example.pesatrack.util.GeminiAdvisorService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

class ChatViewModel(
    private val repository: PesaTrackRepository,
    private val currencySymbol: String = "KES"
) : ViewModel() {

    private val _messages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                text = "Hello! 👋 I'm **PesaBot**, your personal financial coach. I have a live view of your spending, savings goals, and budgets. Ask me anything like:\n\n• *\"Analyze my spending this month\"*\n• *\"Where am I losing money?\"*\n• *\"How can I save more for my goals?\"*\n• *\"Can I afford a KES 5,000 purchase right now?\"*",
                isUser = false
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun sendMessage(userText: String) {
        if (userText.isBlank()) return

        val userMessage = ChatMessage(text = userText.trim(), isUser = true)
        _messages.value = _messages.value + userMessage
        _isLoading.value = true

        viewModelScope.launch {
            val financialContext = buildFinancialContext()
            val history = _messages.value.map { Pair(it.text, it.isUser) }

            val result = GeminiAdvisorService.getAdvice(
                userMessage = userText.trim(),
                financialContext = financialContext,
                conversationHistory = history
            )

            val botReply = if (result.isSuccess) {
                ChatMessage(text = result.getOrNull() ?: "I'm ready for your next question!", isUser = false)
            } else {
                ChatMessage(
                    text = "⚠️ ${result.exceptionOrNull()?.message ?: "Could not connect to AI advisor. Please check your connection."}",
                    isUser = false
                )
            }

            _messages.value = _messages.value + botReply
            _isLoading.value = false
        }
    }

    private suspend fun buildFinancialContext(): String {
        return try {
            val activePeriod: BudgetPeriodEntity? = repository.getActivePeriod().firstOrNull()
            val periodId = activePeriod?.id ?: 1L

            val transactions: List<TransactionEntity> = repository.getTransactionsByPeriod(periodId).firstOrNull() ?: emptyList()
            val categories: List<CategoryEntity> = repository.getAllCategories().firstOrNull() ?: emptyList()
            val goals: List<GoalEntity> = repository.getAllGoals().firstOrNull() ?: emptyList()

            var totalIncome = 0.0
            var totalExpense = 0.0
            val expenseByCategory = mutableMapOf<String, Double>()

            val categoryMap = categories.associateBy { it.id }

            transactions.forEach { tx ->
                if (tx.type.equals("INCOME", ignoreCase = true)) {
                    totalIncome += tx.amount
                } else {
                    totalExpense += tx.amount
                    val catName = categoryMap[tx.categoryId]?.name ?: "Uncategorized"
                    expenseByCategory[catName] = (expenseByCategory[catName] ?: 0.0) + tx.amount
                }
            }

            val netSavings = totalIncome - totalExpense
            val savingsRate = if (totalIncome > 0) ((netSavings / totalIncome) * 100).toInt() else 0

            val sb = StringBuilder()
            sb.append("Currency: $currencySymbol\n")
            sb.append("Active Budget Period: ${activePeriod?.name ?: "Current Period"}\n")
            sb.append("Total Income: $currencySymbol ${String.format(Locale.US, "%,.2f", totalIncome)}\n")
            sb.append("Total Expenses: $currencySymbol ${String.format(Locale.US, "%,.2f", totalExpense)}\n")
            sb.append("Net Remaining Balance: $currencySymbol ${String.format(Locale.US, "%,.2f", netSavings)}\n")
            sb.append("Savings Rate: $savingsRate%\n\n")

            sb.append("Top Expense Categories:\n")
            if (expenseByCategory.isEmpty()) {
                sb.append("  (No recorded expenses yet for this period)\n")
            } else {
                expenseByCategory.entries.sortedByDescending { it.value }.take(6).forEach { (cat, amount) ->
                    val percentage = if (totalExpense > 0) ((amount / totalExpense) * 100).toInt() else 0
                    sb.append("  - $cat: $currencySymbol ${String.format(Locale.US, "%,.2f", amount)} ($percentage% of expenses)\n")
                }
            }

            sb.append("\nActive Financial Goals:\n")
            if (goals.isEmpty()) {
                sb.append("  (No active goals created yet)\n")
            } else {
                goals.forEach { g ->
                    val progress = if (g.targetAmount > 0) ((g.currentAmount / g.targetAmount) * 100).toInt() else 0
                    sb.append("  - ${g.title}: $currencySymbol ${String.format(Locale.US, "%,.2f", g.currentAmount)} / $currencySymbol ${String.format(Locale.US, "%,.2f", g.targetAmount)} ($progress% achieved)\n")
                }
            }

            sb.toString()
        } catch (e: Exception) {
            "Financial context summary currently unavailable: ${e.message}"
        }
    }
}
