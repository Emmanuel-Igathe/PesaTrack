package com.example.pesatrack.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pesatrack.data.local.entity.DetectedTransactionEntity
import com.example.pesatrack.data.local.entity.TransactionEntity
import com.example.pesatrack.ui.components.getCategoryIcon
import com.example.pesatrack.ui.components.TransactionAmount
import com.example.pesatrack.ui.components.splitTransactionDescription
import androidx.compose.ui.text.style.TextOverflow
import com.example.pesatrack.ui.dialogs.AddTransactionDialog
import com.example.pesatrack.ui.dialogs.ManualPasteMessageDialog
import com.example.pesatrack.ui.dialogs.ReviewDetectedTransactionDialog
import com.example.pesatrack.ui.theme.AlertRed
import com.example.pesatrack.ui.theme.IncomeBlue
import com.example.pesatrack.ui.theme.SavingsPurple
import com.example.pesatrack.ui.viewmodel.MainViewModel
import com.example.pesatrack.util.SmsInboxScanner
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val currencyInfo by viewModel.currentCurrencyInfo.collectAsState()
    val transactions by viewModel.activePeriodTransactions.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val pendingTransactions by viewModel.pendingDetectedTransactions.collectAsState()
    val pendingCount by viewModel.pendingDetectedCount.collectAsState()
    val isScanningSms by viewModel.isScanningSms.collectAsState()

    var selectedFilter by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showManualPasteDialog by remember { mutableStateOf(false) }
    var detectedForReview by remember { mutableStateOf<DetectedTransactionEntity?>(null) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var applyToSimilar by remember { mutableStateOf(false) }
    var scanFeedbackMessage by remember { mutableStateOf<String?>(null) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.scanAndImportDeviceMessages(context) { scanned, imported ->
                scanFeedbackMessage = if (imported > 0) {
                    "Scanned $scanned messages. Successfully imported $imported transactions!"
                } else {
                    "Scanned $scanned messages. All financial transactions are already up-to-date!"
                }
            }
        } else {
            scanFeedbackMessage = "SMS permission was denied. Cannot scan messages from device."
        }
    }

    val filteredList = when (selectedFilter) {
        "EXPENSE" -> transactions.filter { it.type == "EXPENSE" }
        "INCOME" -> transactions.filter { it.type == "INCOME" }
        "SAVINGS" -> transactions.filter { it.type == "SAVINGS" }
        else -> transactions
    }

    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("History", fontWeight = FontWeight.Bold) },
                actions = {
                    // 1. Scan SMS & Banking messages on device
                    IconButton(
                        onClick = {
                            if (SmsInboxScanner.hasPermission(context)) {
                                viewModel.scanAndImportDeviceMessages(context) { scanned, imported ->
                                    scanFeedbackMessage = if (imported > 0) {
                                        "Scanned $scanned messages. Imported $imported new transactions!"
                                    } else {
                                        "Scanned $scanned messages. All transactions are up-to-date!"
                                    }
                                }
                            } else {
                                smsPermissionLauncher.launch(android.Manifest.permission.READ_SMS)
                            }
                        },
                        enabled = !isScanningSms
                    ) {
                        if (isScanningSms) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Sms,
                                contentDescription = "Scan Device Messages (M-PESA, Banks, MMFs, PayPal, Payoneer)",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // 2. Paste manual message
                    IconButton(onClick = { showManualPasteDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.PostAdd,
                            contentDescription = "Paste SMS / Message",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Transaction")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // Scanning Status Banner
            if (isScanningSms) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Scanning device inbox for M-PESA, Bank and MMF messages...",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Scan feedback message
            val feedback = scanFeedbackMessage
            if (feedback != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = feedback,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { scanFeedbackMessage = null },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Filter Tabs with Pending Review Badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("ALL" to "All", "EXPENSE" to "Expenses", "INCOME" to "Income", "SAVINGS" to "Savings").forEach { (type, label) ->
                    FilterChip(
                        selected = selectedFilter == type,
                        onClick = { selectedFilter = type },
                        label = { Text(label) }
                    )
                }

                // Pending Review Filter Chip
                FilterChip(
                    selected = selectedFilter == "PENDING",
                    onClick = { selectedFilter = "PENDING" },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Pending Review")
                            if (pendingCount > 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ) {
                                    Text("$pendingCount")
                                }
                            }
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.MarkChatUnread,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }

            // Banner reminder when pending transactions exist and user is on another tab
            if (pendingCount > 0 && selectedFilter != "PENDING") {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clickable { selectedFilter = "PENDING" }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "$pendingCount New Transactions Detected",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "From your SMS & app notifications. Tap to review.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // MAIN LIST AREA
            if (selectedFilter == "PENDING") {
                // PENDING REVIEW LIST
                if (pendingTransactions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "All Caught Up!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "No pending transactions waiting for review.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${pendingTransactions.size} detected to confirm",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { viewModel.approveAllPendingTransactions() }) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Approve All")
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(pendingTransactions, key = { it.id }) { detected ->
                            val isIncome = detected.type == "INCOME"
                            val color = if (isIncome) IncomeBlue else AlertRed

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { detectedForReview = detected },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = detected.sender,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }

                                        Text(
                                            text = String.format("%s%s %,.2f", if (isIncome) "+" else "-", currencyInfo.symbol, detected.amount),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = color
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(color.copy(alpha = 0.15f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = getCategoryIcon(detected.suggestedCategoryName),
                                                contentDescription = null,
                                                tint = color,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = detected.counterparty,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${dateFormat.format(Date(detected.timestamp))} • ${detected.suggestedCategoryName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Action buttons row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = { viewModel.dismissDetectedTransaction(detected) }
                                        ) {
                                            Text("Dismiss", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = { viewModel.approveDetectedTransaction(detected) },
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Approve")
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }

            } else {
                // NORMAL TRANSACTIONS HISTORY LIST
                if (filteredList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No transactions found in this category.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredList, key = { it.id }) { tx ->
                            val cat = categories.firstOrNull { it.id == tx.categoryId }
                            val catName = cat?.name ?: "General"
                            val isIncome = tx.type == "INCOME"
                            val isSavings = tx.type == "SAVINGS"

                            val color = when {
                                isIncome -> IncomeBlue
                                isSavings -> SavingsPurple
                                else -> AlertRed
                            }

                            Card(
                                onClick = { editingTx = tx; applyToSimilar = false },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(color.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = getCategoryIcon(catName),
                                            contentDescription = null,
                                            tint = color
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        // "EDDYBELL SHOP (M-PESA)" -> name + source, same as on Home
                                        val (name, source) = splitTransactionDescription(tx.description.ifBlank { catName })
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = listOfNotNull(source, catName, dateFormat.format(Date(tx.date))).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.End) {
                                        TransactionAmount(tx = tx, currencySymbol = currencyInfo.symbol, homeCurrencyCode = currencyInfo.code)
                                        IconButton(
                                            onClick = { viewModel.deleteTransaction(tx) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Delete",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            }
        }
    }

    // Dialog: Add Manual Transaction
    if (showAddDialog) {
        AddTransactionDialog(
            initialType = if (selectedFilter in listOf("EXPENSE", "INCOME", "SAVINGS")) selectedFilter else "EXPENSE",
            categories = categories,
            currencySymbol = currencyInfo.symbol,
            onCreateCategory = { name, type, icon, colorHex, monthlyBudget, onCreated ->
                viewModel.addCategory(name, type, icon, colorHex, monthlyBudget, onCreated)
            },
            onDismiss = { showAddDialog = false },
            onConfirm = { amount, type, categoryId, desc ->
                viewModel.addTransaction(amount, type, categoryId, desc)
                showAddDialog = false
            }
        )
    }
    
    // Dialog: Edit a transaction from History
    val currentEdit = editingTx
    if (currentEdit != null) {
        val name = currentEdit.description.substringBefore(" (").trim()
        val similarCount = transactions.count {
            it.id != currentEdit.id &&
                it.type == currentEdit.type &&
                it.categoryId == currentEdit.categoryId &&
                it.description.substringBefore(" (").trim().equals(name, ignoreCase = true)
        }
        AddTransactionDialog(
            title = "Edit Transaction",
            initialType = currentEdit.type,
            categories = categories,
            currencySymbol = currencyInfo.symbol,
            initialAmount = currentEdit.amount.toBigDecimal().stripTrailingZeros().toPlainString(),
            initialDescription = currentEdit.description,
            initialCategoryId = currentEdit.categoryId,
            similarLabel = "Also change the other \"$name\" transactions ($similarCount this month, plus older months)",
            applyToSimilar = applyToSimilar,
            onApplyToSimilarChange = { applyToSimilar = it },
            onCreateCategory = { catName, type, icon, colorHex, monthlyBudget, onCreated ->
                viewModel.addCategory(catName, type, icon, colorHex, monthlyBudget, onCreated)
            },
            onDismiss = { editingTx = null },
            onConfirm = { amount, type, categoryId, desc ->
                val amountChanged = amount != currentEdit.amount
                viewModel.updateTransaction(
                    original = currentEdit,
                    edited = currentEdit.copy(
                        amount = amount,
                        type = type,
                        categoryId = categoryId,
                        description = desc,
                        originalAmount = if (amountChanged) null else currentEdit.originalAmount,
                        originalCurrency = if (amountChanged) null else currentEdit.originalCurrency
                    ),
                    applyToSimilar = applyToSimilar
                )
                editingTx = null
            }
        )
    }

    // Dialog: Review Specific Detected Transaction
    val currentReview = detectedForReview
    if (currentReview != null) {
        ReviewDetectedTransactionDialog(
            detected = currentReview,
            categories = categories,
            currencySymbol = currencyInfo.symbol,
            onDismiss = { detectedForReview = null },
            onConfirm = { catId, amount, desc ->
                viewModel.approveDetectedTransaction(
                    detected = currentReview,
                    overrideCategoryId = catId,
                    overrideAmount = amount,
                    overrideDescription = desc
                )
                detectedForReview = null
            }
        )
    }

    // Dialog: Paste & Test SMS / Message
    if (showManualPasteDialog) {
        ManualPasteMessageDialog(
            currencySymbol = currencyInfo.symbol,
            onDismiss = { showManualPasteDialog = false },
            onParsedAndConfirmed = { rawText ->
                viewModel.parseAndProcessMessage(rawText)
                showManualPasteDialog = false
                selectedFilter = "PENDING"
            }
        )
    }
}
