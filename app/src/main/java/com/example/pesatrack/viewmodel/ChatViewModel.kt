package com.example.pesatrack.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pesatrack.data.local.entity.BudgetPeriodEntity
import com.example.pesatrack.data.local.entity.CategoryEntity
import com.example.pesatrack.data.local.entity.FinancialGoalEntity
import com.example.pesatrack.data.local.entity.TransactionEntity
import com.example.pesatrack.data.repository.FinanceRepository
import com.example.pesatrack.util.AppLanguages
import com.example.pesatrack.util.GeminiAdvisorService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Chat",
    val updatedAt: Long = System.currentTimeMillis(),
    val messages: List<ChatMessage> = emptyList()
)

class ChatViewModel(
    private val repository: FinanceRepository,
    private val currencySymbol: String = "KES"
) : ViewModel() {

    private val _sessions = MutableStateFlow<List<ChatSession>>(emptyList())
    val sessions: StateFlow<List<ChatSession>> = _sessions.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    // Current messages for the active chat (empty list shows the ChatGPT/Claude-style Welcome page).
    // Blank messages are hidden: PesaBot's bubble only appears once its first words arrive.
    val messages: StateFlow<List<ChatMessage>> = combine(_sessions, _activeSessionId) { list, activeId ->
        list.firstOrNull { it.id == activeId }?.messages?.filter { it.text.isNotBlank() } ?: emptyList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val userName: StateFlow<String> = repository.userPreferences.userProfileFlow
        .map { profile -> profile.fullName.ifBlank { "Friend" } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Friend")

    private val _liveSnapshotSummary = MutableStateFlow("")
    val liveSnapshotSummary: StateFlow<String> = _liveSnapshotSummary.asStateFlow()

    init {
        viewModelScope.launch {
            repository.userPreferences.clearLegacyGeminiApiKey()
            val savedJson = repository.userPreferences.chatSessionsJsonFlow.first()
            val loaded = deserializeSessions(savedJson)
            if (loaded.isNotEmpty()) {
                _sessions.value = loaded
                // Start cleanly on a fresh Welcome screen; previous chats remain accessible in History
                _activeSessionId.value = null
            }
            refreshLiveBanner()
        }
    }

    private suspend fun refreshLiveBanner() {
        try {
            val activePeriod = repository.getActivePeriod().firstOrNull()
            val periodId = activePeriod?.id ?: 1L
            val txs = repository.getTransactionsByPeriod(periodId).firstOrNull() ?: emptyList()
            val income = txs.filter { it.type.equals("INCOME", true) }.sumOf { it.amount }
            val expense = txs.filter { it.type.equals("EXPENSE", true) }.sumOf { it.amount }
            val goalsCount = repository.getActiveGoals().firstOrNull()?.size ?: 0
            val net = income - expense
            _liveSnapshotSummary.value =
                "Balance: $currencySymbol ${String.format(Locale.US, "%,.0f", net)} • ${txs.size} transactions • $goalsCount goals"
        } catch (_: Exception) {
            _liveSnapshotSummary.value = ""
        }
    }

    fun startNewChat() {
        _activeSessionId.value = null
    }

    fun selectChat(sessionId: String) {
        if (_sessions.value.any { it.id == sessionId }) {
            _activeSessionId.value = sessionId
        }
    }

    fun deleteChat(sessionId: String) {
        viewModelScope.launch {
            val updated = _sessions.value.filterNot { it.id == sessionId }
            _sessions.value = updated
            if (_activeSessionId.value == sessionId) {
                _activeSessionId.value = null
            }
            persistSessions(updated)
        }
    }

    fun sendMessage(userText: String) {
        val cleanText = userText.trim()
        if (cleanText.isBlank() || _isLoading.value) return

        val now = System.currentTimeMillis()
        val userMessage = ChatMessage(text = cleanText, isUser = true, timestamp = now)

        // Ensure there is an active session or create a new one titled from the first message
        var targetId = _activeSessionId.value
        val priorHistory: List<Pair<String, Boolean>>
        val updatedSessions = _sessions.value.toMutableList()

        if (targetId == null || updatedSessions.none { it.id == targetId }) {
            priorHistory = emptyList()
            val newSession = ChatSession(
                title = cleanText.take(40) + if (cleanText.length > 40) "..." else "",
                updatedAt = now,
                messages = listOf(userMessage)
            )
            targetId = newSession.id
            _activeSessionId.value = targetId
            updatedSessions.add(0, newSession)
        } else {
            val idx = updatedSessions.indexOfFirst { it.id == targetId }
            val existing = updatedSessions[idx]
            priorHistory = existing.messages.map { Pair(it.text, it.isUser) }
            val updatedTitle = if (existing.messages.isEmpty()) {
                cleanText.take(40) + if (cleanText.length > 40) "..." else ""
            } else {
                existing.title
            }
            updatedSessions[idx] = existing.copy(
                title = updatedTitle,
                updatedAt = now,
                messages = existing.messages + userMessage
            )
            // Move active session to top
            val moved = updatedSessions.removeAt(idx)
            updatedSessions.add(0, moved)
        }

        _sessions.value = updatedSessions
        _isLoading.value = true

        viewModelScope.launch {
            persistSessions(updatedSessions)

            val financialContext = buildFinancialContext()
            val langCode = repository.userPreferences.appLanguageFlow.firstOrNull() ?: "en"
            val langName = AppLanguages.getByCode(langCode).englishName

            // An empty PesaBot bubble that fills in as the words arrive (hidden while still empty)
            val sessionId = targetId!!
            val botMessage = ChatMessage(text = "", isUser = false)
            _sessions.value = _sessions.value.map { s ->
                if (s.id == sessionId) s.copy(messages = s.messages + botMessage) else s
            }

            val reply = StringBuilder()
            try {
                GeminiAdvisorService.streamAdvice(
                    userMessage = cleanText,
                    financialContext = financialContext,
                    conversationHistory = priorHistory,
                    responseLanguage = langName
                ).collect { piece ->
                    reply.append(piece)
                    updateBotMessage(sessionId, botMessage.id, reply.toString())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val warning = "⚠️ ${e.message ?: "Could not connect to PesaBot. Please check your connection."}"
                updateBotMessage(sessionId, botMessage.id, if (reply.isEmpty()) warning else "$reply\n\n$warning")
            }

            // Only now unlock the Send button, so a second question can't start mid-reply
            _isLoading.value = false
            persistSessions(_sessions.value)
        }
    }
    /**Replaces the text of one message:used to fill PesaBots Bubble as the words stream in.*/
    private fun updateBotMessage(sessionId:String, messageId: String, text: String) {
        _sessions.value = _sessions.value.map {
            s -> 
            if (s.id != sessionId) s 
            else s.copy(
                updatedAt = System.currentTimeMillis(),
                messages = s.messages.map {
                    if (it.id == messageId)
                    it.copy(text = text)
               else it             
                }
            )
        }
    }

    private suspend fun persistSessions(list: List<ChatSession>) {
        try {
            // Keep up to 20 recent sessions to keep DataStore lean
            val trimmed = list.take(20)
            val arr = JSONArray()
            trimmed.forEach { s ->
                val msgsArr = JSONArray()
                s.messages.forEach { m ->
                    msgsArr.put(
                        JSONObject()
                            .put("id", m.id)
                            .put("text", m.text)
                            .put("isUser", m.isUser)
                            .put("timestamp", m.timestamp)
                    )
                }
                arr.put(
                    JSONObject()
                        .put("id", s.id)
                        .put("title", s.title)
                        .put("updatedAt", s.updatedAt)
                        .put("messages", msgsArr)
                )
            }
            repository.userPreferences.saveChatSessionsJson(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun deserializeSessions(rawJson: String): List<ChatSession> {
        if (rawJson.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(rawJson)
            val result = mutableListOf<ChatSession>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val msgsArr = obj.optJSONArray("messages") ?: JSONArray()
                val msgs = mutableListOf<ChatMessage>()
                for (j in 0 until msgsArr.length()) {
                    val m = msgsArr.getJSONObject(j)
                    msgs.add(
                        ChatMessage(
                            id = m.optString("id", UUID.randomUUID().toString()),
                            text = m.optString("text", ""),
                            isUser = m.optBoolean("isUser", false),
                            timestamp = m.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
                result.add(
                    ChatSession(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        title = obj.optString("title", "Previous Chat"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        messages = msgs
                    )
                )
            }
            result.sortedByDescending { it.updatedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun buildFinancialContext(): String {
        return try {
            val activePeriod: BudgetPeriodEntity? = repository.getActivePeriod().firstOrNull()
            val periodId = activePeriod?.id ?: 1L

            val transactions: List<TransactionEntity> = repository.getTransactionsByPeriod(periodId).firstOrNull() ?: emptyList()
            val categories: List<CategoryEntity> = repository.getAllCategories().firstOrNull() ?: emptyList()
            val goals: List<FinancialGoalEntity> = repository.getActiveGoals().firstOrNull() ?: emptyList()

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
            sb.append("User Name: ${userName.value}\n")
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
                    val progress = if (g.targetAmount > 0) ((g.savedAmount / g.targetAmount) * 100).toInt() else 0
                    sb.append("  - ${g.title}: $currencySymbol ${String.format(Locale.US, "%,.2f", g.savedAmount)} / $currencySymbol ${String.format(Locale.US, "%,.2f", g.targetAmount)} ($progress% achieved)\n")
                }
            }

            val mmfPlan = repository.userPreferences.mmfPlanFlow.firstOrNull()
            if (mmfPlan != null && mmfPlan.isConfigured) {
                sb.append("\nUser's Active MMF / Savings Plan:\n")
                sb.append("  - Fund / Institution: ${mmfPlan.fundName}\n")
                sb.append("  - Contribution: $currencySymbol ${String.format(Locale.US, "%,.2f", mmfPlan.contributionAmount)} (${mmfPlan.frequency})\n")
                sb.append("  - Current Balance: $currencySymbol ${String.format(Locale.US, "%,.2f", mmfPlan.currentBalance)}\n")
                sb.append("  - Expected Annual Yield: ${mmfPlan.annualYieldPercent}%\n")
            }

            sb.toString()
        } catch (e: Exception) {
            "Financial context summary currently unavailable: ${e.message}"
        }
    }
}
