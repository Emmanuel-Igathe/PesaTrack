package com.example.pesatrack.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.pesatrack.data.local.entity.FinancialGoalEntity
import com.example.pesatrack.data.local.entity.TransactionEntity
import com.example.pesatrack.ui.components.SmartAlertBanner
import com.example.pesatrack.ui.components.StatCard
import com.example.pesatrack.ui.components.getCategoryIcon
import com.example.pesatrack.ui.components.splitTransactionDescription
import com.example.pesatrack.ui.dialogs.AddGoalDialog
import com.example.pesatrack.ui.dialogs.AddTransactionDialog
import com.example.pesatrack.ui.dialogs.CurrencyPickerDialog
import com.example.pesatrack.ui.theme.*
import com.example.pesatrack.ui.viewmodel.MainViewModel
import com.example.pesatrack.util.AppTranslations
import com.example.pesatrack.util.LocalAppLanguage
import com.example.pesatrack.util.LocalAppStrings
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onNavigateToGoals: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val currencyInfo by viewModel.currentCurrencyInfo.collectAsState()
    val period by viewModel.activePeriod.collectAsState()
    val totalIncome by viewModel.totalIncome.collectAsState()
    val totalExpenses by viewModel.totalExpenses.collectAsState()
    val totalSavings by viewModel.totalSavings.collectAsState()
    val transactions by viewModel.activePeriodTransactions.collectAsState()
    val activeGoals by viewModel.activeGoals.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val alertState by viewModel.budgetAlertState.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val pendingCount by viewModel.pendingDetectedCount.collectAsState()
    val voiceReaderEnabled by viewModel.voiceReaderEnabled.collectAsState()
    val isVoiceSpeaking by viewModel.isVoiceSpeaking.collectAsState()
    val strings = LocalAppStrings.current
    val appLanguage = LocalAppLanguage.current

    var showAddTxDialog by remember { mutableStateOf(false) }
    var initialTxType by remember { mutableStateOf("EXPENSE") }
    var showAddGoalDialog by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showCalculatorDialog by remember { mutableStateOf(false) }

    val netBalance = totalIncome - totalExpenses
    val budgetLimit = period?.totalIncome ?: 0.0
    val budgetSpentRatio = if (budgetLimit > 0) (totalExpenses / budgetLimit).toFloat().coerceIn(0f, 1f) else 0f
    // Every time Home comes on screen (app opened,or you come back to it): quietly catch up on new sms

    val context = LocalContext.current
    LifecycleResumeEffect(Unit) {
        viewModel.autoScanInBackground(context)
        onPauseOrDispose {}
    }

    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        com.example.pesatrack.ui.components.PesaTrackLogoIcon(size = 34.dp)
                        Column {
                            Text(
                                text = if (userName.isNotBlank()) "${strings.greetingPrefix} ${userName.trim().substringBefore(" ")}" else "PesaTrack",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            val todayFormatted = remember {
                                java.text.SimpleDateFormat("EEEE, dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date())
                            }
                            Text(
                                text = todayFormatted,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (voiceReaderEnabled) {
                        IconButton(onClick = {
                            if (isVoiceSpeaking) {
                                viewModel.stopSpeaking()
                            } else {
                                val speech = AppTranslations.buildDashboardSummarySpeech(
                                    languageCode = appLanguage.code,
                                    userName = userName,
                                    currencyName = currencyInfo.name,
                                    netBalance = netBalance,
                                    totalIncome = totalIncome,
                                    totalExpenses = totalExpenses
                                )
                                viewModel.speakText(speech)
                            }
                        }) {
                            Icon(
                                imageVector = if (isVoiceSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isVoiceSpeaking) strings.stopReading else strings.readAloud,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = { showCalculatorDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Calculate,
                            contentDescription = "Tariff Calculator",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    // Currency Flag & Picker chip
                    AssistChip(
                        onClick = { showCurrencyDialog = true },
                        label = { Text("${currencyInfo.flag} ${currencyInfo.code}") }
                    )
                    // Profile avatar (first letter of the name) -> My Profile page
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = userName.trim().take(1).uppercase().ifEmpty { "?" },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    initialTxType = "EXPENSE"
                    showAddTxDialog = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(strings.logExpense) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Smart Budget Alert (80% warning or Over-budget)
            item {
                AnimatedVisibility(visible = alertState.hasAlert) {
                    SmartAlertBanner(
                        isExceeded = alertState.isExceeded,
                        message = alertState.message
                    )
                }
            }

            // Pending Detected Transactions from Notifications/SMS
            if (pendingCount > 0) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToTransactions() },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MarkChatUnread,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Column {
                                    Text(
                                        text = "$pendingCount New Transactions Detected",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "From your SMS & messages. Tap to review.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Overview Balance Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (netBalance < 0) OverspentRed else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = strings.netAvailableBalance,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format("%s %,.2f", currencyInfo.symbol, netBalance),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        if (netBalance < 0) {
                            Text(
                                text = "You've spent more than you received this period",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))

                        // Budget usage progress
                        if (budgetLimit > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = strings.periodBudgetSpent,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = "${((totalExpenses / budgetLimit) * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { budgetSpentRatio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (totalExpenses >= budgetLimit) AlertRed else AlertAmber,
                                trackColor = Color.White.copy(alpha = 0.3f),
                            )
                        }
                    }
                }
            }

            // Stat Cards (Income / Pocket Money & Expenses)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = strings.totalIncome,
                        amount = totalIncome,
                        currencySymbol = currencyInfo.symbol,
                        color = IncomeBlue,
                        icon = Icons.Default.ArrowDownward,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = strings.totalSpent,
                        amount = totalExpenses,
                        currencySymbol = currencyInfo.symbol,
                        color = AlertRed,
                        icon = Icons.Default.ArrowUpward,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Quick Action Buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.applyRecurringExpensesToCurrentPeriod() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.applyBills,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            initialTxType = "INCOME"
                            showAddTxDialog = true
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.addIncome,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            initialTxType = "SAVINGS"
                            showAddTxDialog = true
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Savings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.addSavings,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            }

            // Financial & Purchase Goals Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TrackChanges,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.goalsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(onClick = onNavigateToGoals) {
                        Text(strings.seeAll)
                    }
                }
            }

            if (activeGoals.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("No active goals yet (e.g. Laptop, Phone, Table)", style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { showAddGoalDialog = true }) {
                                Text("+ Set a Goal")
                            }
                        }
                    }
                }
            } else {
                items(activeGoals.take(3)) { goal ->
                    GoalDashboardItem(
                        goal = goal,
                        currencySymbol = currencyInfo.symbol,
                        onCheckedChange = { isAchieved ->
                            viewModel.toggleGoalAchieved(goal.id, isAchieved)
                        }
                    )
                }
            }

            // Recent Transactions Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.recentTransactions,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onNavigateToTransactions) {
                        Text(strings.seeAll)
                    }
                }
            }

            if (transactions.isEmpty()) {
                item {
                    Text(
                        text = "No transactions logged in this period yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                items(transactions.take(5)) { tx ->
                    val category = categories.firstOrNull { it.id == tx.categoryId }
                    val catName = category?.name ?: "General"
                    val isIncome = tx.type == "INCOME"

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (isIncome) IncomeBlue.copy(alpha = 0.15f) else AlertRed.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = getCategoryIcon(catName),
                                    contentDescription = null,
                                    tint = if (isIncome) IncomeBlue else AlertRed
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                // "EDDYBELL SHOP (M-PESA)" -> name = "EDDYBELL SHOP", source = "M-PESA"
                                val (name, source) = splitTransactionDescription(tx.description.ifBlank { catName })
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    // "M-PESA · 18 Dec, 10:55 pm" (or just the date if there is no source)
                                    text = listOfNotNull(source, dateFormat.format(Date(tx.date))).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = String.format("%s%s %,.2f", if (isIncome) "+" else "-", currencyInfo.symbol, tx.amount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isIncome) IncomeBlue else AlertRed
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }

    // Dialogs
    if (showAddTxDialog) {
        AddTransactionDialog(
            initialType = initialTxType,
            categories = categories,
            currencySymbol = currencyInfo.symbol,
            onCreateCategory = { name, type, icon, colorHex, monthlyBudget, onCreated ->
                viewModel.addCategory(name, type, icon, colorHex, monthlyBudget, onCreated)
            },
            onDismiss = { showAddTxDialog = false },
            onConfirm = { amount, type, categoryId, desc ->
                viewModel.addTransaction(amount, type, categoryId, desc)
            }
        )
    }

    if (showAddGoalDialog) {
        AddGoalDialog(
            currencySymbol = currencyInfo.symbol,
            onDismiss = { showAddGoalDialog = false },
            onConfirm = { title, target, saved, type ->
                viewModel.addGoal(title, target, saved, type, null)
            }
        )
    }

    if (showCurrencyDialog) {
        CurrencyPickerDialog(
            currentCode = currencyInfo.code,
            onDismiss = { showCurrencyDialog = false },
            onSelect = { code ->
                viewModel.setCurrency(code)
            }
        )
    }

    if (showCalculatorDialog) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showCalculatorDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                CalculatorScreen(
                    viewModel = viewModel,
                    onBack = { showCalculatorDialog = false }
                )
            }
        }
    }
}

@Composable
fun GoalDashboardItem(
    goal: FinancialGoalEntity,
    currencySymbol: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val progress = if (goal.targetAmount > 0) (goal.savedAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
    val percent = (progress * 100).toInt()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = goal.isAchieved,
                onCheckedChange = onCheckedChange
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldGreen
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = EmeraldGreen
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = String.format("%s %,.0f / %,.0f", currencySymbol, goal.savedAmount, goal.targetAmount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
